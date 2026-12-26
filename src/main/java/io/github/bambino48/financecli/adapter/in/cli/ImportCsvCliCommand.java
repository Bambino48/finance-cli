package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.application.exception.DuplicateTransactionException;
import io.github.bambino48.financecli.application.exception.ImportCategoryNotFoundException;
import io.github.bambino48.financecli.application.service.ImportTransactionsService;
import io.github.bambino48.financecli.domain.model.AccountName;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "import", description = "Import a UTF-8 CSV batch of income and expenses into one account.")
final class ImportCsvCliCommand implements Callable<Integer> {
    private final Supplier<ImportTransactionsService> service;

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

    ImportCsvCliCommand(Supplier<ImportTransactionsService> service) {
        this.service = service;
    }

    @Override
    public Integer call() {
        var name = new AccountName(account);
        var rows = TransactionCsvImport.read(file);
        try {
            int count = service.get().importBatch(name, rows);
            spec.commandLine().getOut().printf("Imported transactions: %d%n", count);
            return 0;
        } catch (ImportCategoryNotFoundException exception) {
            throw new CliErrors.OperationRejectedException(
                    "Category not found for CSV record " + exception.recordNumber() + ".");
        } catch (DuplicateTransactionException exception) {
            throw new CliErrors.OperationRejectedException("Duplicate transaction. No CSV rows were imported.");
        }
    }
}
