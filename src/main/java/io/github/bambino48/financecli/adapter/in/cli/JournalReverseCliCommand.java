package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlOperationReversal;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlOperationsJournal.Origin;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "reverse", description = "Append a compensating entry for one original operation.")
final class JournalReverseCliCommand implements Callable<Integer> {
    private final Supplier<DataSource> connection;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--origin", required = true, description = "Original operation type (EXTERNAL or TRANSFER).")
    private Origin origin;

    @Option(names = "--id", required = true, description = "Original operation ID.")
    private UUID id;

    @Option(names = "--reason", required = true, description = "Reason for the reversal.")
    private String reason;

    JournalReverseCliCommand() {
        this(() -> PostgreSqlComposition.dataSource(System.getenv()));
    }

    JournalReverseCliCommand(Supplier<DataSource> connection) {
        this.connection = connection;
    }

    @Override
    public Integer call() {
        var note = new TransactionDescription(reason);
        if (note.isEmpty()) {
            throw new CliErrors.InputException("A reversal requires a reason.");
        }
        var reversalId = UUID.randomUUID();
        return switch (new PostgreSqlOperationReversal(connection.get()).reverse(origin, id, reversalId, note)) {
            case NOT_FOUND -> throw new CliErrors.OperationRejectedException("Original operation not found.");
            case ALREADY_REVERSED -> throw new CliErrors.OperationRejectedException("Operation already reversed.");
            case INSUFFICIENT_FUNDS ->
                throw new CliErrors.OperationRejectedException("Insufficient funds for reversal.");
            case RECORDED -> {
                spec.commandLine().getOut().println(reversalId);
                yield 0;
            }
        };
    }
}
