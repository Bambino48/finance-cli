package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.file.PrivateExportFile;
import io.github.bambino48.financecli.adapter.out.file.TransactionCsvWriter;
import io.github.bambino48.financecli.adapter.out.file.TransactionJsonWriter;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlTransactionQueryRepository;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.InvalidDateRangeException;
import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import io.github.bambino48.financecli.domain.model.AccountName;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "export", description = "Export an account's transaction history as a private file.")
final class ExportCliCommand implements Callable<Integer> {
    private static final int MAX_ROWS = 10_000;
    private final History history;

    @FunctionalInterface
    interface History {
        List<TransactionView> read(AccountName account, LocalDate from, LocalDate to);
    }

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--format", required = true, description = "Export format (csv or json).")
    private String format;

    @Option(names = "--account", required = true, description = "Account name.")
    private String account;

    @Option(
            names = "--output",
            required = true,
            description = "New file with the matching extension in an existing directory.")
    private Path output;

    @Option(names = "--from", description = "First financial date, inclusive (YYYY-MM-DD).")
    private LocalDate from;

    @Option(names = "--to", description = "Last financial date, inclusive (YYYY-MM-DD).")
    private LocalDate to;

    ExportCliCommand() {
        this(ExportCliCommand::readHistory);
    }

    ExportCliCommand(History history) {
        this.history = history;
    }

    @Override
    public Integer call() {
        var selected = format.toLowerCase(Locale.ROOT);
        if (!selected.equals("csv") && !selected.equals("json")) {
            throw new CliErrors.InputException("Use --format csv or --format json.");
        }
        if (output.getFileName() == null
                || !output.getFileName().toString().toLowerCase(Locale.ROOT).endsWith("." + selected)) {
            throw new CliErrors.InputException("The output filename must match the selected format.");
        }
        var name = new AccountName(account);
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidDateRangeException();
        }
        var entries = history.read(name, from, to);
        if (entries.size() > MAX_ROWS) {
            throw new CliErrors.InputException("The export exceeds 10000 entries. Narrow the date range.");
        }
        try {
            PrivateExportFile.write(output, writer -> {
                if (selected.equals("json")) {
                    new TransactionJsonWriter().write(writer, entries);
                } else {
                    new TransactionCsvWriter().write(writer, entries);
                }
            });
        } catch (FileAlreadyExistsException exception) {
            throw new CliErrors.InputException("The export destination already exists.");
        } catch (IOException | UnsupportedOperationException | SecurityException exception) {
            throw new CliErrors.ExportException();
        }
        spec.commandLine().getOut().printf(Locale.ROOT, "Exported %d entries.%n", entries.size());
        return 0;
    }

    private static List<TransactionView> readHistory(AccountName name, LocalDate from, LocalDate to) {
        var source = PostgreSqlComposition.dataSource(System.getenv());
        var id = new PostgreSqlAccountRepository(source)
                .findByName(name)
                .orElseThrow(AccountNotFoundException::new)
                .id();
        var query = new SearchTransactionsQuery(
                id,
                Optional.ofNullable(from),
                Optional.ofNullable(to),
                Optional.empty(),
                Optional.empty(),
                0,
                SearchTransactionsQuery.MAX_LIMIT);
        return new PostgreSqlTransactionQueryRepository(source).readForExport(query, MAX_ROWS);
    }
}
