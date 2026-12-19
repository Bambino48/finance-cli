package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCategoryRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlTransactionQueryRepository;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.CategoryNotFoundException;
import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.TransactionEntryKind;
import io.github.bambino48.financecli.application.port.in.TransactionSort;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import io.github.bambino48.financecli.application.service.SearchTransactionsService;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(description = "Read a page of account history, including incoming and outgoing transfers.")
final class TransactionHistoryCliCommand implements Callable<Integer> {
    private final Supplier<DataSource> connection;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--account", required = true, description = "Account name.")
    private String account;

    @Option(names = "--from", description = "First occurred date, inclusive (YYYY-MM-DD).")
    private LocalDate from;

    @Option(names = "--to", description = "Last occurred date, inclusive (YYYY-MM-DD).")
    private LocalDate to;

    @Option(names = "--category", description = "Category name. Specify --kind if the name exists in both types.")
    private String category;

    @Option(names = "--kind", description = "Entry kind: ${COMPLETION-CANDIDATES}.")
    private TransactionEntryKind kind;

    @Option(names = "--offset", defaultValue = "0", description = "Number of matching entries to skip.")
    private int offset;

    @Option(names = "--limit", defaultValue = "50", description = "Page size from 1 to 200.")
    private int limit;

    @Option(names = "--min-amount", description = "Inclusive minimum amount in the account currency.")
    private String minAmount;

    @Option(names = "--max-amount", description = "Inclusive maximum amount in the account currency.")
    private String maxAmount;

    @Option(names = "--sort", defaultValue = "DATE_DESC", description = "Sort order: ${COMPLETION-CANDIDATES}.")
    private TransactionSort sort;

    TransactionHistoryCliCommand() {
        this(() -> AccountCommands.dataSource(System.getenv()));
    }

    TransactionHistoryCliCommand(Supplier<DataSource> connection) {
        this.connection = connection;
    }

    @Override
    public Integer call() {
        try {
            var name = new AccountName(account);
            var minimum = amountBound(minAmount);
            var maximum = amountBound(maxAmount);
            DataSource source = connection.get();
            var id = new PostgreSqlAccountRepository(source)
                    .findByName(name)
                    .orElseThrow(AccountNotFoundException::new)
                    .id();
            var query = new SearchTransactionsQuery(
                    id,
                    Optional.ofNullable(from),
                    Optional.ofNullable(to),
                    Optional.ofNullable(category).map(value -> categoryId(source, new CategoryName(value))),
                    Optional.ofNullable(kind),
                    offset,
                    limit,
                    minimum,
                    maximum,
                    sort);
            var service = new SearchTransactionsService(new PostgreSqlTransactionQueryRepository(source));
            service.searchTransactions(query).forEach(this::print);
            return 0;
        } catch (AccountNotFoundException exception) {
            return error("Account not found.", 1);
        } catch (CategoryNotFoundException exception) {
            return error("Category not found for the selected kind.", 1);
        } catch (CategoryFilterException exception) {
            return error(exception.getMessage(), 2);
        } catch (IllegalArgumentException exception) {
            return error("Invalid history arguments. Check the dates, amounts and pagination.", 2);
        } catch (RuntimeException exception) {
            return error("Could not read history. Check local PostgreSQL configuration and schema.", 1);
        }
    }

    private static Optional<BigDecimal> amountBound(String input) {
        return Optional.ofNullable(input).map(value -> {
            if (!value.matches("[0-9]{1,19}(?:\\.[0-9]{1,9})?")) {
                throw new IllegalArgumentException("Expected a nonnegative plain decimal amount");
            }
            return new BigDecimal(value);
        });
    }

    private CategoryId categoryId(DataSource source, CategoryName name) {
        var types = Arrays.stream(CategoryType.values())
                .filter(type -> Optional.ofNullable(kind)
                        .map(Enum::name)
                        .orElse(type.name())
                        .equals(type.name()))
                .toList();
        if (types.isEmpty()) {
            throw new CategoryFilterException("Transfer entries have no category.");
        }
        var repository = new PostgreSqlCategoryRepository(source);
        var matches = types.stream()
                .flatMap(type -> repository.findIdByNameAndType(name, type).stream())
                .toList();
        if (matches.size() > 1) {
            throw new CategoryFilterException("Category name is ambiguous. Specify --kind INCOME or EXPENSE.");
        }
        return matches.stream().findFirst().orElseThrow(CategoryNotFoundException::new);
    }

    private void print(TransactionView entry) {
        spec.commandLine()
                .getOut()
                .printf(
                        "%s\t%s\t%s\t%s %s\t%s\t%s%n",
                        entry.id(),
                        entry.occurredOn(),
                        entry.kind(),
                        entry.amount().amount().toPlainString(),
                        entry.amount().currency().getCurrencyCode(),
                        entry.categoryId().map(id -> id.value().toString()).orElse(""),
                        entry.description().value());
    }

    private int error(String message, int code) {
        spec.commandLine().getErr().println(message);
        return code;
    }

    private static final class CategoryFilterException extends IllegalArgumentException {
        private CategoryFilterException(String message) {
            super(message);
        }
    }
}
