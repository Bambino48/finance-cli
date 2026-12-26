package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlOperationsJournal;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import io.github.bambino48.financecli.domain.model.LedgerAccount;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "list", description = "List committed accounting operations, newest first.")
final class JournalListCliCommand implements Callable<Integer> {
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

    JournalListCliCommand() {
        this(() -> PostgreSqlComposition.dataSource(System.getenv()));
    }

    JournalListCliCommand(Supplier<DataSource> connection) {
        this.connection = connection;
    }

    @Override
    public Integer call() {
        var operations = new PostgreSqlOperationsJournal(connection.get()).list(offset, limit);
        var out = spec.commandLine().getOut();
        out.println("Origin\tId\tDate\tSide\tAccount type\tAccount id\tCurrency\tAmount\tReverses");
        for (var operation : operations) {
            var entry = operation.entry();
            for (var line : entry.entries()) {
                var account = switch (line.account()) {
                    case LedgerAccount.Asset asset ->
                        "ASSET\t" + asset.accountId().value();
                    case LedgerAccount.Nominal nominal ->
                        nominal.type() + "\t" + nominal.categoryId().value();
                    case LedgerAccount.CurrencyClearing ignored -> "CURRENCY_CLEARING\t-";
                    case LedgerAccount.OpeningEquity ignored -> "OPENING_EQUITY\t-";
                };
                var amount = line.posting().amount();
                out.printf(
                        "%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s%n",
                        operation.origin(),
                        entry.id(),
                        entry.occurredOn(),
                        line.posting().side(),
                        account,
                        amount.currency().getCurrencyCode(),
                        amount.amount().toPlainString(),
                        java.util.Objects.toString(operation.reversesId(), "-"));
            }
        }
        return 0;
    }
}
