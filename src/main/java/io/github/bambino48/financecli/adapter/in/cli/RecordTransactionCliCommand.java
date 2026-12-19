package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCategoryRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlFinancialUnitOfWork;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.CategoryNotFoundException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.port.in.RecordExpenseCommand;
import io.github.bambino48.financecli.application.port.in.RecordIncomeCommand;
import io.github.bambino48.financecli.application.service.RecordExternalTransactionService;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionId;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InsufficientFundsException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "add", description = "Record a transaction against an account and a category.")
final class RecordTransactionCliCommand implements Callable<Integer> {
    private final TransactionKind kind;
    private final Supplier<DataSource> connection;
    private final Clock clock;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--account", required = true, description = "Account name.")
    private String account;

    @Option(names = "--category", required = true, description = "Category name within the transaction type.")
    private String category;

    @Option(names = "--amount", required = true, description = "Positive decimal amount.")
    private String amount;

    @Option(names = "--currency", required = true, description = "ISO currency code matching the account.")
    private String currency;

    @Option(names = "--date", description = "Occurred date (YYYY-MM-DD). Defaults to today in UTC.")
    private LocalDate date;

    @Option(names = "--description", defaultValue = "", description = "Optional transaction description.")
    private String description;

    RecordTransactionCliCommand(TransactionKind kind) {
        this(kind, () -> AccountCommands.dataSource(System.getenv()), Clock.systemUTC());
    }

    RecordTransactionCliCommand(TransactionKind kind, Supplier<DataSource> connection, Clock clock) {
        this.kind = kind;
        this.connection = connection;
        this.clock = clock;
    }

    @Override
    public Integer call() {
        try {
            var accountName = new AccountName(account);
            var categoryName = new CategoryName(category);
            Money money = parseMoney(amount, currency);
            var note = new TransactionDescription(description);
            LocalDate occurredOn = Optional.ofNullable(date).orElseGet(() -> LocalDate.now(clock));
            Transaction transaction = record(accountName, categoryName, money, occurredOn, note);
            spec.commandLine().getOut().println(transaction.id().value());
            return 0;
        } catch (AccountNotFoundException exception) {
            return error("Account not found.", 1);
        } catch (CategoryNotFoundException exception) {
            return error("Category not found for this transaction type.", 1);
        } catch (InsufficientFundsException exception) {
            return error("Insufficient funds.", 1);
        } catch (CurrencyMismatchException exception) {
            return error("Currency must match the account currency.", 2);
        } catch (FinancialCommitConflictException exception) {
            return error("The account changed concurrently. Retry the operation.", 1);
        } catch (IllegalArgumentException exception) {
            return error("Invalid transaction arguments. Use --help for usage.", 2);
        } catch (RuntimeException exception) {
            return error("Could not record the transaction. Check local PostgreSQL configuration and schema.", 1);
        }
    }

    static Money parseMoney(String amount, String currency) {
        if (!amount.matches("[0-9]+(?:\\.[0-9]+)?")) {
            throw new IllegalArgumentException("Expected a plain decimal amount");
        }
        Money money = Money.of(amount, currency);
        if (!money.isPositive()) {
            throw new IllegalArgumentException("Expected a positive amount");
        }
        return money;
    }

    private Transaction record(
            AccountName name,
            CategoryName categoryName,
            Money money,
            LocalDate occurredOn,
            TransactionDescription note) {
        DataSource source = connection.get();
        var accounts = new PostgreSqlAccountRepository(source);
        var categories = new PostgreSqlCategoryRepository(source);
        var accountId = accounts.findByName(name)
                .orElseThrow(AccountNotFoundException::new)
                .id();
        var categoryType = CategoryType.valueOf(kind.name());
        var categoryId =
                categories.findIdByNameAndType(categoryName, categoryType).orElseThrow(CategoryNotFoundException::new);
        var service = new RecordExternalTransactionService(
                accounts,
                categories,
                new PostgreSqlFinancialUnitOfWork(source),
                () -> new TransactionId(UUID.randomUUID()),
                clock);
        return switch (kind) {
            case INCOME ->
                service.recordIncome(new RecordIncomeCommand(accountId, money, categoryId, occurredOn, note));
            case EXPENSE ->
                service.recordExpense(new RecordExpenseCommand(accountId, money, categoryId, occurredOn, note));
        };
    }

    private int error(String message, int code) {
        spec.commandLine().getErr().println(message);
        return code;
    }
}
