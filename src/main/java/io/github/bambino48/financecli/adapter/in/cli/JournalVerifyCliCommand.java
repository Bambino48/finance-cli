package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlOperationsJournal;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import io.github.bambino48.financecli.domain.model.LedgerEntry;
import io.github.bambino48.financecli.domain.model.PostingBalance;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "verify", description = "Verify a page of journal operations and show exact totals by currency.")
final class JournalVerifyCliCommand implements Callable<Integer> {
    private final Supplier<DataSource> connection;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--offset", defaultValue = "0", description = "Number of operations to skip.")
    private int offset;

    @Option(names = "--limit", defaultValue = "50", description = "Number of operations from 1 to 200.")
    private int limit;

    JournalVerifyCliCommand() {
        this(() -> PostgreSqlComposition.dataSource(System.getenv()));
    }

    JournalVerifyCliCommand(Supplier<DataSource> connection) {
        this.connection = connection;
    }

    @Override
    public Integer call() {
        // Reading constructs and validates each JournalEntry before any page totals are computed.
        var operations = new PostgreSqlOperationsJournal(connection.get()).list(offset, limit);
        var totals = PostingBalance.totals(operations.stream()
                .flatMap(operation -> operation.entry().entries().stream())
                .map(LedgerEntry::posting)
                .toList());
        var out = spec.commandLine().getOut();
        out.printf("Operations verified: %d%n", operations.size());
        out.println("Currency\tDebits\tCredits\tDifference");
        for (var total : totals) {
            out.printf(
                    "%s\t%s\t%s\t%s%n",
                    total.debits().currency().getCurrencyCode(),
                    total.debits().amount().toPlainString(),
                    total.credits().amount().toPlainString(),
                    total.difference().amount().toPlainString());
        }
        return 0;
    }
}
