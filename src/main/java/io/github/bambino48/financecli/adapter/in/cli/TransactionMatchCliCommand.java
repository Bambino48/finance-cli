package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlTransactionMatching;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlTransactionMatching.Request;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlTransactionMatching.Status;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import io.github.bambino48.financecli.domain.model.AccountName;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "match", description = "Match CSV records against the active transactions of an account.")
final class TransactionMatchCliCommand implements Callable<Integer> {
    private final Supplier<DataSource> connection;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--account", required = true, description = "Existing account name.")
    private String account;

    @Option(names = "--file", required = true, description = "UTF-8 CSV file using the import format.")
    private Path file;

    TransactionMatchCliCommand() {
        this(() -> PostgreSqlComposition.dataSource(System.getenv()));
    }

    TransactionMatchCliCommand(Supplier<DataSource> connection) {
        this.connection = connection;
    }

    @Override
    public Integer call() {
        var name = new AccountName(account);
        var rows = TransactionCsvImport.read(file);
        var source = connection.get();
        var selected =
                new PostgreSqlAccountRepository(source).findByName(name).orElseThrow(AccountNotFoundException::new);
        var requests = rows.stream()
                .map(row -> new Request(
                        row.number(), row.kind(), row.category(), row.amount(), row.date(), row.description()))
                .toList();
        var matches = new PostgreSqlTransactionMatching(source).match(selected.id(), requests);
        var out = spec.commandLine().getOut();
        out.println("Record\tStatus\tTransaction id");
        for (var match : matches) {
            out.printf("%d\t%s\t%s%n", match.record(), match.status(), Objects.toString(match.transactionId(), "-"));
        }
        return matches.stream().allMatch(match -> match.status() == Status.MATCHED) ? 0 : 1;
    }
}
