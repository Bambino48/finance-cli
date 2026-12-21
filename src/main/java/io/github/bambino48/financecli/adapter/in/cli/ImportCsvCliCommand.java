package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCategoryRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlFinancialUnitOfWork;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.DuplicateTransactionException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.port.out.PersistenceCommitResult;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionId;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "import", description = "Import a UTF-8 CSV batch of income and expenses into one account.")
final class ImportCsvCliCommand implements Callable<Integer> {
    private final Supplier<DataSource> connection;
    private final Clock clock;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--file", required = true, description = "Path to the CSV file.")
    private Path file;

    @Option(names = "--account", required = true, description = "Existing account name.")
    private String account;

    ImportCsvCliCommand() {
        this(() -> AccountCommands.dataSource(System.getenv()), Clock.systemUTC());
    }

    ImportCsvCliCommand(Supplier<DataSource> connection, Clock clock) {
        this.connection = connection;
        this.clock = clock;
    }

    @Override
    public Integer call() {
        var name = new AccountName(account);
        var rows = TransactionCsvImport.read(file);
        var source = connection.get();
        var accounts = new PostgreSqlAccountRepository(source);
        var id = accounts.findByName(name)
                .orElseThrow(AccountNotFoundException::new)
                .id();
        var expected = accounts.findById(id).orElseThrow(AccountNotFoundException::new);
        var categories = new PostgreSqlCategoryRepository(source);
        var transactions = new ArrayList<Transaction>();
        var recordedAt = clock.instant();
        for (var row : rows) {
            var categoryId = categories
                    .findIdByNameAndType(row.category(), row.kind().requiredCategoryType())
                    .orElseThrow(() -> new CliErrors.OperationRejectedException(
                            "Category not found for CSV record " + row.number() + "."));
            var category = categories
                    .findById(categoryId)
                    .orElseThrow(() -> new CliErrors.OperationRejectedException(
                            "Category not found for CSV record " + row.number() + "."));
            var transactionId = new TransactionId(UUID.randomUUID());
            transactions.add(
                    row.kind() == TransactionKind.INCOME
                            ? Transaction.income(
                                    transactionId,
                                    id,
                                    row.amount(),
                                    category,
                                    row.date(),
                                    recordedAt,
                                    row.description())
                            : Transaction.expense(
                                    transactionId,
                                    id,
                                    row.amount(),
                                    category,
                                    row.date(),
                                    recordedAt,
                                    row.description()));
        }
        try {
            if (new PostgreSqlFinancialUnitOfWork(source).recordExternalBatch(expected, transactions)
                    != PersistenceCommitResult.COMMITTED) {
                throw new FinancialCommitConflictException();
            }
        } catch (DuplicateTransactionException exception) {
            throw new CliErrors.OperationRejectedException("Duplicate transaction. No CSV rows were imported.");
        }
        spec.commandLine().getOut().printf("Imported transactions: %d%n", transactions.size());
        return 0;
    }
}
