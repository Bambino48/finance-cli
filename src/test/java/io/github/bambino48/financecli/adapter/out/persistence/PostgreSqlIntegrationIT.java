package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.bambino48.financecli.application.port.in.CashFlowComparison;
import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.CashFlowTotals;
import io.github.bambino48.financecli.application.port.in.CategorySpending;
import io.github.bambino48.financecli.application.port.in.FinancialDashboard.CurrencyBalance;
import io.github.bambino48.financecli.application.port.in.ListAccountsQuery;
import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.TransactionEntryKind;
import io.github.bambino48.financecli.application.port.out.PersistenceCommitResult;
import io.github.bambino48.financecli.application.port.out.RepositoryCreateResult;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.application.service.PostDueRecurringTransactionsService;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.BudgetPeriod;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.RecurrenceFrequency;
import io.github.bambino48.financecli.domain.model.RecurringTransaction;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionId;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import io.github.bambino48.financecli.domain.model.Transfer;
import io.github.bambino48.financecli.domain.model.TransferId;
import io.github.bambino48.financecli.domain.model.TransferResult;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Currency;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.postgresql.ds.PGSimpleDataSource;

class PostgreSqlIntegrationIT {
    @Test
    void concurrentRecurringExpenseAndReplayChangeTheBalanceOnce() throws Exception {
        var source = dataSource();
        var accounts = new PostgreSqlAccountRepository(source);
        var categories = new PostgreSqlCategoryRepository(source);
        var id = AccountId.from("64000000-0000-0000-0000-000000000001");
        var category = new Category(
                CategoryId.from("64000000-0000-0000-0000-000000000002"),
                new CategoryName("Recurring test expense"),
                CategoryType.EXPENSE);
        var amount = Money.of("10", "XOF");
        var account = new Account(id, new AccountName("ZZZ Recurring"), amount.currency(), amount);
        assertThat(accounts.addIfNameAvailable(account)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(categories.addIfNameAvailable(category)).isEqualTo(RepositoryCreateResult.CREATED);
        LocalDate date = LocalDate.of(2026, 1, 31);
        var rule = new RecurringTransaction(
                new UUID(0, 64),
                id,
                category,
                TransactionKind.EXPENSE,
                amount,
                date,
                RecurrenceFrequency.MONTHLY,
                TransactionDescription.empty());
        var service = new PostDueRecurringTransactionsService(
                accounts,
                categories,
                new PostgreSqlFinancialUnitOfWork(source),
                new PostgreSqlPostedTransactionLookup(source),
                Clock.systemUTC());
        var created = new PostDueRecurringTransactionsService.Batch(1, 1, 0);
        var skipped = new PostDueRecurringTransactionsService.Batch(1, 0, 1);

        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                start.await();
                return service.postDue(rule, 0, date, 1);
            });
            var second = executor.submit(() -> {
                start.await();
                return service.postDue(rule, 0, date, 1);
            });
            start.countDown();
            assertThat(java.util.List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(created, skipped);
        }
        assertThat(service.postDue(rule, 0, date, 1)).isEqualTo(skipped);
        var persisted = accounts.findById(id).orElseThrow();
        assertThat(persisted.version()).isEqualTo(1);
        assertThat(persisted.account().balance()).isEqualTo(Money.of("0", "XOF"));
        var history = new PostgreSqlTransactionQueryRepository(source)
                .searchTransactions(new SearchTransactionsQuery(
                        id, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), 0, 10));
        assertThat(history).singleElement().satisfies(entry -> {
            assertThat(entry.kind()).isEqualTo(TransactionEntryKind.EXPENSE);
            assertThat(entry.occurredOn()).isEqualTo(date);
            assertThat(entry.amount()).isEqualTo(amount);
        });
    }

    private static final String JDBC_URL = requiredEnvironment("FINANCECLI_IT_JDBC_URL");
    private static final String USERNAME = requiredEnvironment("FINANCECLI_IT_USERNAME");
    private static final String PASSWORD = requiredEnvironment("FINANCECLI_IT_PASSWORD");

    @TempDir
    static Path bootstrapDirectory;

    @BeforeAll
    static void migrateSchemaAndVerifyChecksums() throws Exception {
        var jar = new CliJarProcess(bootstrapDirectory);
        var db = cliDatabaseConfiguration();
        assertThat(jar.run(db, "init").success()).isEqualTo("Database schema is ready. Migrations applied: 7.");
        assertThat(jar.run(db, "init").success()).isEqualTo("Database schema is ready. Migrations applied: 0.");
    }

    @Test
    void tracksExpensesAcrossAccountsWithInclusiveDatesAndCurrencyIsolation() throws SQLException {
        var category = CategoryId.from("58000000-0000-0000-0000-000000000001");
        try (var connection = openConnection();
                var statement = connection.createStatement()) {
            statement.execute("""
                    INSERT INTO accounts (id, display_name, normalized_name, currency_code, currency_fraction_digits)
                    VALUES ('58000000-0000-0000-0000-000000000011', 'ZZZ Budget One', 'zzz budget one', 'EUR', 2),
                           ('58000000-0000-0000-0000-000000000012', 'ZZZ Budget Two', 'zzz budget two', 'EUR', 2),
                           ('58000000-0000-0000-0000-000000000013', 'ZZZ Budget XOF', 'zzz budget xof', 'XOF', 0);
                    INSERT INTO categories (id, display_name, normalized_name, category_type)
                    VALUES ('58000000-0000-0000-0000-000000000001', 'Budget Food', 'budget food', 'EXPENSE'),
                           ('58000000-0000-0000-0000-000000000002', 'Budget Other', 'budget other', 'EXPENSE'),
                           ('58000000-0000-0000-0000-000000000003', 'Budget Pay', 'budget pay', 'INCOME');
                    INSERT INTO external_transactions
                        (id, account_id, category_id, transaction_kind, amount_minor,
                         currency_code, currency_fraction_digits, occurred_on, recorded_at)
                    SELECT ('58000000-0000-0000-0000-00000000002' || sample.n)::uuid,
                           account.id, category.id, category.category_type, sample.amount,
                           account.currency_code, account.currency_fraction_digits, sample.day::date,
                           TIMESTAMPTZ '2026-01-31 00:00:00+00'
                    FROM (VALUES (1, 11, 1, '2026-01-01', 25),
                                 (2, 12, 1, '2026-01-31', 75),
                                 (3, 11, 1, '2025-12-31', 500),
                                 (4, 12, 1, '2026-02-01', 500),
                                 (5, 13, 1, '2026-01-15', 999),
                                 (6, 11, 2, '2026-01-15', 500),
                                 (7, 11, 3, '2026-01-15', 500)) AS sample(n, acct, cat, day, amount)
                    JOIN accounts account ON account.id =
                        ('58000000-0000-0000-0000-0000000000' || sample.acct)::uuid
                    JOIN categories category ON category.id =
                        ('58000000-0000-0000-0000-00000000000' || sample.cat)::uuid;
                    INSERT INTO transfers
                        (id, source_account_id, destination_account_id, amount_minor,
                         currency_code, currency_fraction_digits, occurred_on, recorded_at)
                    VALUES ('58000000-0000-0000-0000-000000000030',
                            '58000000-0000-0000-0000-000000000011', '58000000-0000-0000-0000-000000000012', 500,
                            'EUR', 2, DATE '2026-01-15', TIMESTAMPTZ '2026-01-15 00:00:00+00');
                    """);
        }
        var spending = new PostgreSqlBudgetSpendingRepository(dataSource());
        var january = BudgetPeriod.monthly(YearMonth.of(2026, 1));

        assertThat(spending.sumExpenses(category, january, Currency.getInstance("EUR")))
                .isEqualTo(Money.of("1", "EUR"));
        assertThat(spending.sumExpenses(category, january, Currency.getInstance("XOF")))
                .isEqualTo(Money.of("999", "XOF"));
        assertThat(spending.sumExpenses(
                        category, BudgetPeriod.monthly(YearMonth.of(2026, 3)), Currency.getInstance("EUR")))
                .isEqualTo(Money.of("0", "EUR"));
    }

    @Test
    void keepsExactPostgreSqlAggregatesBeyondBigintAndHandlesOverlappingPeriods() throws SQLException {
        try (var connection = openConnection();
                var statement = connection.createStatement()) {
            statement.execute("""
                    INSERT INTO accounts
                        (id, display_name, normalized_name, currency_code, currency_fraction_digits, balance_minor)
                    VALUES ('74000000-0000-0000-0000-000000000011', 'ZZZ Aggregate One', 'zzz aggregate one',
                            'BHD', 3, 9223372036854775807),
                           ('74000000-0000-0000-0000-000000000012', 'ZZZ Aggregate Two', 'zzz aggregate two',
                            'BHD', 3, 9223372036854775807);
                    INSERT INTO categories (id, display_name, normalized_name, category_type)
                    VALUES ('74000000-0000-0000-0000-000000000021', 'Aggregate Pay', 'aggregate pay', 'INCOME'),
                           ('74000000-0000-0000-0000-000000000022', 'Aggregate Z Supplies',
                            'aggregate z supplies', 'EXPENSE'),
                           ('74000000-0000-0000-0000-000000000023', 'Aggregate A Supplies',
                            'aggregate a supplies', 'EXPENSE');
                    INSERT INTO external_transactions
                        (id, account_id, category_id, transaction_kind, amount_minor,
                         currency_code, currency_fraction_digits, occurred_on, recorded_at)
                    SELECT sample.id::uuid, account.id, category.id, category.category_type, sample.amount,
                           account.currency_code, account.currency_fraction_digits, sample.day::date,
                           TIMESTAMPTZ '2040-03-01 00:00:00+00'
                    FROM (VALUES ('74000000-0000-0000-0000-000000000031', 11, 21,
                                  9223372036854775807, '2040-02-28'),
                                 ('74000000-0000-0000-0000-000000000032', 12, 21,
                                  9223372036854775807, '2040-02-29'),
                                 ('74000000-0000-0000-0000-000000000033', 11, 22,
                                  9223372036854775807, '2040-02-28'),
                                 ('74000000-0000-0000-0000-000000000034', 12, 22,
                                  9223372036854775807, '2040-02-29'),
                                 ('74000000-0000-0000-0000-000000000035', 11, 23, 1, '2040-03-01'))
                        AS sample(id, acct, cat, amount, day)
                    JOIN accounts account ON account.id =
                        ('74000000-0000-0000-0000-0000000000' || sample.acct)::uuid
                    JOIN categories category ON category.id =
                        ('74000000-0000-0000-0000-0000000000' || sample.cat)::uuid;
                    """);
        }
        var source = dataSource();
        var cashFlow = new PostgreSqlCashFlow(source);
        var first = LocalDate.of(2040, 2, 28);
        var leapDay = first.plusDays(1);
        var last = leapDay.plusDays(1);
        var baseline = new CashFlowQuery(first, leapDay);
        var comparison = new CashFlowQuery(leapDay, last);
        var empty = new CashFlowQuery(last.plusDays(1), last.plusDays(1));
        var large = Money.of("18446744073709551.614", "BHD");
        var baselineTotals = new CashFlowTotals(large, large);
        var comparisonTotals =
                new CashFlowTotals(Money.of("9223372036854775.807", "BHD"), Money.of("9223372036854775.808", "BHD"));
        var zero = Money.of("0", "BHD");
        var zeroTotals = new CashFlowTotals(zero, zero);

        assertThat(cashFlow.read(baseline)).containsExactly(baselineTotals);
        assertThat(cashFlow.compare(baseline, comparison)).singleElement().satisfies(result -> {
            assertThat(result).isEqualTo(new CashFlowComparison(baselineTotals, comparisonTotals));
            assertThat(result.change().net()).isEqualTo(Money.of("-0.001", "BHD"));
        });
        assertThat(cashFlow.compare(baseline, empty))
                .containsExactly(new CashFlowComparison(baselineTotals, zeroTotals));
        assertThat(cashFlow.compare(empty, baseline))
                .containsExactly(new CashFlowComparison(zeroTotals, baselineTotals));
        assertThat(cashFlow.compare(empty, empty)).isEmpty();
        assertThat(new PostgreSqlCategorySpending(source).read(new CashFlowQuery(first, last)))
                .containsExactly(
                        new CategorySpending("Aggregate Z Supplies", large),
                        new CategorySpending("Aggregate A Supplies", Money.of("0.001", "BHD")));
        assertThat(new PostgreSqlFinancialDashboard(source).read().balances()).contains(new CurrencyBalance(large, 2));
        assertThat(new PostgreSqlBudgetSpendingRepository(source)
                        .sumExpenses(
                                CategoryId.from("74000000-0000-0000-0000-000000000022"),
                                new BudgetPeriod(first, last),
                                Currency.getInstance("BHD")))
                .isEqualTo(large);
    }

    @Test
    void packagedCliRunsFinancialWorkflowAgainstMigratedPostgreSql(@TempDir Path directory) throws Exception {
        CliJarProcess jar = new CliJarProcess(directory);
        Map<String, String> db = cliDatabaseConfiguration();
        jar.run(db, "account", "create", "--name", "ZZZ E2E Cash").success();
        jar.run(db, "account", "create", "--name", "ZZZ E2E Wallet").success();
        jar.run(db, "account", "create", "--name", "ZZZ E2E KWD", "--currency", "KWD")
                .success();
        jar.run(db, "category", "create", "--name", "E2E Salary", "--type", "INCOME")
                .success();
        jar.run(db, "category", "create", "--name", "E2E Food", "--type", "EXPENSE")
                .success();
        String income = jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        "zzz e2e cash",
                        "--category",
                        "E2E Salary",
                        "--amount",
                        "1000",
                        "--currency",
                        "XOF",
                        "--date",
                        "2031-01-01",
                        "--description",
                        "=1+1, Café")
                .success();
        String expense = jar.run(
                        db,
                        "expense",
                        "add",
                        "--account",
                        "ZZZ E2E Cash",
                        "--category",
                        "E2E Food",
                        "--amount",
                        "100",
                        "--currency",
                        "XOF",
                        "--date",
                        "2031-01-02")
                .success();
        String transfer = jar.run(
                        db,
                        "transfer",
                        "--from",
                        "ZZZ E2E Cash",
                        "--to",
                        "ZZZ E2E Wallet",
                        "--amount",
                        "250",
                        "--currency",
                        "XOF",
                        "--date",
                        "2031-01-03")
                .success();
        jar.run(
                        db,
                        "transfer",
                        "--from",
                        "ZZZ E2E Cash",
                        "--to",
                        "ZZZ E2E Wallet",
                        "--amount",
                        "651",
                        "--currency",
                        "XOF")
                .rejected(1, "Insufficient funds");
        jar.run(db, "account", "create", "--name", "zzz e2e cash").rejected(1, "already exists");

        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ E2E Cash").success())
                .isEqualTo("650 XOF");
        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ E2E Wallet").success())
                .isEqualTo("250 XOF");
        assertThat(jar.run(db, "account", "list", "--limit", "200").success())
                .contains("\tZZZ E2E Cash\t650 XOF", "\tZZZ E2E Wallet\t250 XOF");
        jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        "ZZZ E2E KWD",
                        "--category",
                        "E2E Salary",
                        "--amount",
                        "5.125",
                        "--currency",
                        "KWD",
                        "--date",
                        "2031-01-02")
                .success();
        assertThat(jar.run(db, "dashboard")
                        .success()
                        .lines()
                        .map(String::strip)
                        .map(line -> line.replaceAll(" +", " "))
                        .toList())
                .contains("Financial dashboard", "Currency Accounts Total balance", "KWD 1 5.125")
                .anyMatch(line -> line.startsWith("XOF "));
        assertThat(jar.run(db, "cash-flow", "--from", "2031-01-01", "--to", "2031-01-03")
                        .success()
                        .lines())
                .containsExactly(
                        "Cash flow: 2031-01-01 to 2031-01-03",
                        "Currency\tIncome\tExpenses\tNet",
                        "KWD\t5.125\t0.000\t5.125",
                        "XOF\t1000\t100\t900");
        assertThat(jar.run(db, "cash-flow", "--from", "2031-01-03", "--to", "2031-01-03")
                        .success())
                .contains("No external transactions");
        assertThat(jar.run(db, "report", "monthly", "--month", "2031-01")
                        .success()
                        .lines())
                .containsExactly(
                        "Monthly financial report: 2031-01 (2031-01-01 to 2031-01-31)",
                        "Currency\tIncome\tExpenses\tNet",
                        "KWD\t5.125\t0.000\t5.125",
                        "XOF\t1000\t100\t900");
        assertThat(jar.run(db, "report", "monthly", "--month", "2031-02").success())
                .contains("No external transactions");
        assertThat(jar.run(db, "transaction", "list", "--account", "ZZZ E2E Cash")
                        .success()
                        .lines()
                        .map(row -> row.split("\t")[0])
                        .toList())
                .containsExactly(transfer, expense, income);
        assertThat(jar.run(db, "transaction", "list", "--account", "ZZZ E2E Wallet")
                        .success())
                .startsWith(transfer + "\t2031-01-03\tTRANSFER_IN\t250 XOF");
        assertThat(jar.run(
                                db,
                                "transaction",
                                "search",
                                "--account",
                                "ZZZ E2E Cash",
                                "--category",
                                "E2E Food",
                                "--kind",
                                "EXPENSE",
                                "--min-amount",
                                "100",
                                "--max-amount",
                                "100")
                        .success())
                .startsWith(expense + "\t2031-01-02\tEXPENSE\t100 XOF");
        assertThat(jar.run(
                                db,
                                "transaction",
                                "search",
                                "--account",
                                "ZZZ E2E Cash",
                                "--sort",
                                "AMOUNT_ASC",
                                "--offset",
                                "1",
                                "--limit",
                                "1")
                        .success())
                .startsWith(transfer + "\t2031-01-03\tTRANSFER_OUT\t250 XOF");
        jar.run(
                        db,
                        "expense",
                        "add",
                        "--account",
                        "ZZZ E2E Cash",
                        "--category",
                        "E2E Food",
                        "--amount",
                        "50",
                        "--currency",
                        "XOF",
                        "--date",
                        "2031-12-31")
                .success();
        jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        "ZZZ E2E Cash",
                        "--category",
                        "E2E Salary",
                        "--amount",
                        "200",
                        "--currency",
                        "XOF",
                        "--date",
                        "2032-01-01")
                .success();
        assertThat(jar.run(db, "report", "annual", "--year", "2031").success().lines())
                .containsExactly(
                        "Annual financial report: 2031 (2031-01-01 to 2031-12-31)",
                        "Currency\tIncome\tExpenses\tNet",
                        "KWD\t5.125\t0.000\t5.125",
                        "XOF\t1000\t150\t850");
        jar.run(db, "category", "create", "--name", "E2E Transit", "--type", "EXPENSE")
                .success();
        jar.run(
                        db,
                        "expense",
                        "add",
                        "--account",
                        "ZZZ E2E Cash",
                        "--category",
                        "E2E Transit",
                        "--amount",
                        "25",
                        "--currency",
                        "XOF",
                        "--date",
                        "2031-01-01")
                .success();
        jar.run(
                        db,
                        "expense",
                        "add",
                        "--account",
                        "ZZZ E2E KWD",
                        "--category",
                        "E2E Food",
                        "--amount",
                        "1.125",
                        "--currency",
                        "KWD",
                        "--date",
                        "2031-01-02")
                .success();
        assertThat(jar.run(db, "report", "expenses-by-category", "--from", "2031-01-01", "--to", "2031-12-31")
                        .success()
                        .lines())
                .containsExactly(
                        "Expenses by category: 2031-01-01 to 2031-12-31",
                        "Currency\tCategory\tExpenses",
                        "KWD\tE2E Food\t1.125",
                        "XOF\tE2E Food\t150",
                        "XOF\tE2E Transit\t25");
        assertThat(jar.run(db, "report", "expenses-by-category", "--from", "2031-01-03", "--to", "2031-01-03")
                        .success())
                .contains("No expenses in this period.");
        assertThat(jar.run(
                                db,
                                "report",
                                "compare",
                                "--baseline-from",
                                "2031-12-31",
                                "--baseline-to",
                                "2031-12-31",
                                "--from",
                                "2031-01-01",
                                "--to",
                                "2031-01-31")
                        .success()
                        .lines())
                .containsExactly(
                        "Baseline: 2031-12-31 to 2031-12-31",
                        "Comparison: 2031-01-01 to 2031-01-31",
                        "Currency\tMetric\tBaseline\tComparison\tChange",
                        "KWD\tIncome\t0.000\t5.125\t5.125",
                        "KWD\tExpenses\t0.000\t1.125\t1.125",
                        "KWD\tNet\t0.000\t4.000\t4.000",
                        "XOF\tIncome\t0\t1000\t1000",
                        "XOF\tExpenses\t50\t125\t75",
                        "XOF\tNet\t-50\t875\t925");
        assertThat(jar.run(
                                db,
                                "report",
                                "forecast",
                                "--baseline-from",
                                "2031-01-01",
                                "--baseline-to",
                                "2031-01-02",
                                "--from",
                                "2031-12-29",
                                "--to",
                                "2031-12-31")
                        .success()
                        .lines())
                .containsExactly(
                        "Baseline: 2031-01-01 to 2031-01-02",
                        "Forecast: 2031-12-29 to 2031-12-31",
                        "Currency\tIncome\tExpenses\tNet",
                        "KWD\t7.688\t1.688\t6.000",
                        "XOF\t1500\t188\t1312");
        assertThat(jar.run(
                                db,
                                "report",
                                "forecast",
                                "--baseline-from",
                                "2031-01-03",
                                "--baseline-to",
                                "2031-01-03",
                                "--from",
                                "2031-01-04",
                                "--to",
                                "2031-01-04")
                        .success())
                .contains("No external transactions in the baseline period.");
        var csv = directory.resolve("history.csv");
        var exportArgs = new String[] {
            "export",
            "--format",
            "csv",
            "--account",
            "ZZZ E2E Cash",
            "--output",
            csv.toString(),
            "--from",
            "2031-01-01",
            "--to",
            "2031-01-03"
        };
        assertThat(jar.run(db, exportArgs).success()).isEqualTo("Exported 4 entries.");
        var content = java.nio.file.Files.readString(csv);
        assertThat(content).contains("TRANSFER_OUT", "\"'=1+1, Café\"").doesNotContain("2031-12-31");
        jar.run(db, exportArgs).rejected(2, "already exists");
        assertThat(java.nio.file.Files.readString(csv)).isEqualTo(content);
        var json = directory.resolve("history.json");
        var jsonArgs = new String[] {
            "export",
            "--format",
            "json",
            "--account",
            "ZZZ E2E Cash",
            "--output",
            json.toString(),
            "--from",
            "2031-01-02",
            "--to",
            "2031-01-03"
        };
        assertThat(jar.run(db, jsonArgs).success()).isEqualTo("Exported 2 entries.");
        var document = java.nio.file.Files.readString(json);
        assertThat(document)
                .startsWith("[")
                .endsWith("]")
                .contains(
                        "\"kind\":\"TRANSFER_OUT\"",
                        "\"category_id\":null",
                        "\"amount\":\"250\"",
                        "\"kind\":\"EXPENSE\"",
                        "\"amount\":\"100\"")
                .doesNotContain("2031-01-01", "2031-12-31");
        jar.run(db, jsonArgs).rejected(2, "already exists");
        assertThat(java.nio.file.Files.readString(json)).isEqualTo(document);
        var journal = jar.run(db, "journal", "list", "--limit", "200")
                .success()
                .lines()
                .toList();
        assertThat(journal)
                .filteredOn(line -> line.startsWith("TRANSFER\t" + transfer + "\t"))
                .hasSize(2)
                .anyMatch(line -> line.contains("\tDEBIT\tASSET\t") && line.endsWith("\tXOF\t250\t-"))
                .anyMatch(line -> line.contains("\tCREDIT\tASSET\t") && line.endsWith("\tXOF\t250\t-"));
        assertThat(journal)
                .filteredOn(line -> line.startsWith("EXTERNAL\t" + expense + "\t"))
                .hasSize(2)
                .anyMatch(line -> line.contains("\tDEBIT\tEXPENSE\t") && line.endsWith("\tXOF\t100\t-"))
                .anyMatch(line -> line.contains("\tCREDIT\tASSET\t") && line.endsWith("\tXOF\t100\t-"));
        assertThat(jar.run(db, "journal", "verify", "--limit", "200").success().lines())
                .contains("Currency\tDebits\tCredits\tDifference")
                .anyMatch(line -> line.startsWith("XOF\t") && line.endsWith("\t0"))
                .anyMatch(line -> line.startsWith("KWD\t") && line.endsWith("\t0.000"));
        var budgetArgs = new String[] {
            "budget", "create", "--category", "e2e food", "--amount", "80", "--currency", "XOF", "--month", "2031-01"
        };
        var budgetId = jar.run(db, budgetArgs).success();
        assertThat(UUID.fromString(budgetId)).isNotNull();
        jar.run(db, budgetArgs).rejected(1, "already exists");
        var kwdBudget = jar.run(
                        db,
                        "budget",
                        "create",
                        "--category",
                        "E2E Food",
                        "--amount",
                        "1.125",
                        "--currency",
                        "KWD",
                        "--month",
                        "2031-01")
                .success();
        jar.run(db, "budget", "create", "--category", "E2E Salary", "--amount", "100", "--month", "2031-01")
                .rejected(1, "Category not found");
        assertThat(jar.run(db, "budget", "list").success().lines())
                .contains(
                        budgetId + "\tE2E Food\t2031-01-01\t2031-01-31\tXOF\t80",
                        kwdBudget + "\tE2E Food\t2031-01-01\t2031-01-31\tKWD\t1.125");
        assertThat(jar.run(db, "budget", "status").success().lines())
                .hasSize(3)
                .contains(
                        budgetId + "\tE2E Food\t2031-01-01\t2031-01-31\tXOF\t80\t100\t20",
                        kwdBudget + "\tE2E Food\t2031-01-01\t2031-01-31\tKWD\t1.125\t1.125\t-");
        jar.run(db, "journal", "reverse", "--origin", "EXTERNAL", "--id", income, "--reason", "Duplicate")
                .rejected(1, "Insufficient funds");
        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ E2E Cash").success())
                .isEqualTo("775 XOF");
        var reversal = jar.run(
                        db,
                        "journal",
                        "reverse",
                        "--origin",
                        "EXTERNAL",
                        "--id",
                        expense,
                        "--reason",
                        "Duplicate expense")
                .success();
        jar.run(db, "journal", "reverse", "--origin", "EXTERNAL", "--id", expense, "--reason", "Retry")
                .rejected(1, "already reversed");
        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ E2E Cash").success())
                .isEqualTo("875 XOF");
        assertThat(jar.run(db, "report", "monthly", "--month", "2031-01")
                        .success()
                        .lines())
                .contains("XOF\t1000\t25\t975");
        assertThat(jar.run(db, "journal", "list", "--limit", "200").success().lines())
                .anyMatch(line -> line.startsWith("EXTERNAL\t" + reversal + "\t2031-01-02\tCREDIT\tEXPENSE\t")
                        && line.endsWith("\tXOF\t100\t" + expense));
        jar.run(db, "journal", "reverse", "--origin", "TRANSFER", "--id", transfer, "--reason", "Wrong account")
                .success();
        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ E2E Cash").success())
                .isEqualTo("1125 XOF");
        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ E2E Wallet").success())
                .isEqualTo("0 XOF");
        assertThat(jar.run(db, "journal", "reconcile", "--account", "zzz e2e cash")
                        .success())
                .contains("\tXOF\t1125\t1125\t0", "Accounts checked: 1. Discrepancies: 0.");
        assertThat(jar.run(db, "journal", "reconcile", "--account", "ZZZ E2E Wallet")
                        .success())
                .contains("\tXOF\t0\t0\t0");
        try (var connection = openConnection();
                var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    UPDATE accounts SET balance_minor = balance_minor + 1 WHERE normalized_name = 'zzz e2e cash'
                    """);
            try {
                var drift = jar.run(db, "journal", "reconcile", "--account", "ZZZ E2E Cash");
                assertThat(drift.code()).isEqualTo(1);
                assertThat(drift.stdout()).contains("\tXOF\t1126\t1125\t1", "Discrepancies: 1.");
                assertThat(jar.run(db, "account", "balance", "--name", "ZZZ E2E Cash")
                                .success())
                        .isEqualTo("1126 XOF");
            } finally {
                statement.executeUpdate("""
                        UPDATE accounts SET balance_minor = balance_minor - 1 WHERE normalized_name = 'zzz e2e cash'
                        """);
            }
        }
    }

    @Test
    void packagedCliPersistsSavingsAndKeepsGoalCurrenciesSeparate(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        var goal = jar.run(db, "savings", "create", "--name", "Laptop", "--target", "5.125", "--currency", "KWD")
                .success();
        var other = jar.run(db, "savings", "create", "--name", "Reserve", "--target", "100", "--currency", "XOF")
                .success();
        var first = jar.run(db, "savings", "contribute", "--goal", goal, "--amount", "1.125", "--date", "2028-02-29")
                .success();
        var second = jar.run(db, "savings", "contribute", "--goal", goal, "--amount", "4.001", "--date", "2028-03-01")
                .success();
        jar.run(db, "savings", "contribute", "--goal", goal, "--amount", "0.0001")
                .rejected(2, "Invalid arguments");
        assertThat(jar.run(db, "savings", "contributions", "--goal", goal)
                        .success()
                        .lines())
                .containsExactly(
                        "Id\tDate\tCurrency\tAmount",
                        second + "\t2028-03-01\tKWD\t4.001",
                        first + "\t2028-02-29\tKWD\t1.125");
        assertThat(jar.run(db, "savings", "status").success().lines())
                .contains(
                        goal + "\tLaptop\tKWD\t5.125\t5.126\t0.000\t100.02\ttrue",
                        other + "\tReserve\tXOF\t100\t0\t100\t0.00\tfalse");
        try (var connection = openConnection()) {
            assertSqlState(connection, """
                    INSERT INTO savings_contributions
                        (id, goal_id, amount_minor, currency_code, currency_fraction_digits, occurred_on)
                    VALUES (gen_random_uuid(), '%s', 1, 'XOF', 0, DATE '2028-03-01')
                    """.formatted(UUID.fromString(goal)), "23503");
        }
    }

    @Test
    void packagedCliPersistsRecurringRulesAndResumesWithoutDoublePosting(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        jar.run(db, "account", "create", "--name", "ZZZ Schedule Cash", "--currency", "JOD")
                .success();
        jar.run(db, "category", "create", "--name", "Schedule Pay", "--type", "INCOME")
                .success();
        var id = jar.run(
                        db,
                        "recurring",
                        "create",
                        "--account",
                        "ZZZ Schedule Cash",
                        "--category",
                        "Schedule Pay",
                        "--kind",
                        "INCOME",
                        "--amount",
                        "1.125",
                        "--start",
                        "2044-01-31",
                        "--frequency",
                        "MONTHLY",
                        "--description",
                        "Scheduled salary")
                .success();
        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ Schedule Cash")
                        .success())
                .isEqualTo("0.000 JOD");
        assertThat(jar.run(db, "recurring", "list").success()).contains(id, "Schedule Pay", "JOD\t1.125\t2044-01-31");
        assertThat(jar.run(db, "recurring", "run", "--rule", id, "--through", "2044-03-31", "--limit", "2")
                        .success()
                        .lines())
                .containsExactly("Recorded: 2", "Already posted: 0", "Next index: 2");
        assertThat(jar.run(db, "recurring", "run", "--rule", id, "--through", "2044-03-31", "--from-index", "2")
                        .success()
                        .lines())
                .containsExactly("Recorded: 1", "Already posted: 0", "Next index: 3");
        assertThat(jar.run(db, "recurring", "run", "--rule", id, "--through", "2044-03-31")
                        .success()
                        .lines())
                .containsExactly("Recorded: 0", "Already posted: 3", "Next index: 3");
        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ Schedule Cash")
                        .success())
                .isEqualTo("3.375 JOD");
        assertThat(jar.run(db, "transaction", "list", "--account", "ZZZ Schedule Cash")
                        .success()
                        .lines())
                .hasSize(3)
                .allMatch(row -> row.endsWith("Scheduled salary"))
                .anyMatch(row -> row.contains("\t2044-02-29\tINCOME\t1.125 JOD"));
    }

    @Test
    void packagedCsvImportCommitsTheWholeBatchOrNothing(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        jar.run(db, "account", "create", "--name", "ZZZ Import Cash", "--currency", "XOF")
                .success();
        jar.run(db, "category", "create", "--name", "Import Pay", "--type", "INCOME")
                .success();
        jar.run(db, "category", "create", "--name", "Import Food", "--type", "EXPENSE")
                .success();
        var file = directory.resolve("statement.csv");
        var header = "kind,category,amount,currency,date,description\n";
        java.nio.file.Files.writeString(
                file,
                header
                        + "INCOME,Import Pay,100,XOF,2060-02-28,Salary\n"
                        + "EXPENSE,Import Food,25,XOF,2060-02-29,\"Lunch, café\"\n");
        var args = new String[] {"import", "--account", "ZZZ Import Cash", "--file", file.toString()};
        try (var imports = Executors.newFixedThreadPool(2)) {
            var first = imports.submit(() -> jar.run(db, args));
            var second = imports.submit(() -> jar.run(db, args));
            assertThat(java.util.List.of(
                            first.get(30, TimeUnit.SECONDS).code(),
                            second.get(30, TimeUnit.SECONDS).code()))
                    .containsExactlyInAnyOrder(0, 1);
        }
        jar.run(db, args).rejected(1, "Duplicate transaction. No CSV rows were imported.");
        java.nio.file.Files.writeString(
                file, header + "INCOME,Import Pay,5,XOF,2060-03-03,New\n" + "INCOME,Import Pay,5,XOF,2060-03-03,New\n");
        jar.run(db, args).rejected(1, "Duplicate transaction. No CSV rows were imported.");
        assertThat(jar.run(db, "journal", "reconcile", "--account", "ZZZ Import Cash")
                        .success())
                .contains("\tXOF\t75\t75\t0");
        java.nio.file.Files.writeString(
                file,
                header
                        + "INCOME,Import Pay,1,XOF,2060-03-01,Staged\n"
                        + "INCOME,Import Pay,9223372036854775808,XOF,2060-03-02,Unstorable\n");
        jar.run(db, args).rejected(2, "Invalid arguments");
        assertThat(jar.run(db, "transaction", "list", "--account", "ZZZ Import Cash")
                        .success()
                        .lines())
                .hasSize(2)
                .anyMatch(line -> line.endsWith("Lunch, café"));
        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ Import Cash")
                        .success())
                .isEqualTo("75 XOF");
        java.nio.file.Files.writeString(file, header + "INCOME,Import Pay,100,XOF,2060-02-28,Other pay\n");
        assertThat(jar.run(db, args).success()).isEqualTo("Imported transactions: 1");
        var original = jar.run(db, "transaction", "list", "--account", "ZZZ Import Cash")
                .success()
                .lines()
                .filter(line -> line.endsWith("Other pay"))
                .findFirst()
                .orElseThrow()
                .split("\t")[0];
        jar.run(db, "journal", "reverse", "--origin", "EXTERNAL", "--id", original, "--reason", "Rebook")
                .success();
        assertThat(jar.run(db, args).success()).isEqualTo("Imported transactions: 1");
        var matchArgs =
                new String[] {"transaction", "match", "--account", "ZZZ Import Cash", "--file", file.toString()};
        assertThat(jar.run(db, matchArgs).success()).contains("2\tMATCHED\t").doesNotContain(original);
        java.nio.file.Files.writeString(
                file,
                header
                        + "INCOME,Import Pay,100,XOF,2060-02-28,Salary\n"
                        + "INCOME,Import Pay,5,XOF,2060-03-03,Missing\n"
                        + "EXPENSE,Import Food,25,XOF,2060-02-29,\"Lunch, café\"\n"
                        + "EXPENSE,Import Food,25,XOF,2060-02-29,\"Lunch, café\"\n");
        var matching = jar.run(db, matchArgs);
        assertThat(matching.code()).isEqualTo(1);
        assertThat(matching.stdout()).contains("2\tMATCHED\t", "3\tUNMATCHED\t-", "4\tAMBIGUOUS\t-", "5\tAMBIGUOUS\t-");
        assertThat(jar.run(db, "account", "balance", "--name", "ZZZ Import Cash")
                        .success())
                .isEqualTo("175 XOF");
    }

    @Test
    void packagedCliUsesConfiguredCurrencyAndExplicitOverrides(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = new HashMap<>(cliDatabaseConfiguration());
        db.put("FINANCECLI_DEFAULT_CURRENCY", "GBP");
        assertThat(jar.run(db, "account", "create", "--name", "ZZZ Configured Currency")
                        .success())
                .endsWith("\t0.00 GBP");
        assertThat(jar.run(db, "account", "create", "--name", "ZZZ Currency Override", "--currency", "JPY")
                        .success())
                .endsWith("\t0 JPY");
        assertThat(jar.run(
                                Map.of(),
                                "currency",
                                "convert",
                                "--amount",
                                "1",
                                "--from",
                                "USD",
                                "--to",
                                "KWD",
                                "--rate",
                                "0.12345",
                                "--rounding",
                                "HALF_UP")
                        .success())
                .isEqualTo("0.123 KWD");
    }

    @Test
    void packagedCliRecordsReconcilesAndReversesCrossCurrencyTransfers(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        var source = "ZZZ FX Source";
        var destination = "ZZZ FX Destination";
        jar.run(db, "account", "create", "--name", source, "--currency", "EUR").success();
        jar.run(db, "account", "create", "--name", destination, "--currency", "XOF")
                .success();
        jar.run(db, "category", "create", "--name", "FX Fixture", "--type", "INCOME")
                .success();
        jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        source,
                        "--category",
                        "FX Fixture",
                        "--amount",
                        "10",
                        "--currency",
                        "EUR",
                        "--date",
                        "2040-01-01")
                .success();

        jar.run(
                        db,
                        "transfer",
                        "--from",
                        source,
                        "--to",
                        destination,
                        "--amount",
                        "1",
                        "--currency",
                        "EUR",
                        "--rate",
                        "600.5")
                .rejected(2, "together");
        jar.run(db, "transfer", "--from", source, "--to", destination, "--amount", "1", "--currency", "EUR")
                .rejected(2, "Currency");
        jar.run(
                        db,
                        "transfer",
                        "--from",
                        source,
                        "--to",
                        destination,
                        "--amount",
                        "1",
                        "--currency",
                        "EUR",
                        "--rate",
                        "600.5",
                        "--rounding",
                        "UNNECESSARY")
                .rejected(2, "requires rounding");
        jar.run(
                        db,
                        "transfer",
                        "--from",
                        source,
                        "--to",
                        destination,
                        "--amount",
                        "1",
                        "--currency",
                        "EUR",
                        "--rate",
                        "0.1",
                        "--rounding",
                        "DOWN")
                .rejected(2, "Invalid arguments");
        assertThat(jar.run(db, "account", "balance", "--name", source).success())
                .isEqualTo("10.00 EUR");
        assertThat(jar.run(db, "account", "balance", "--name", destination).success())
                .isEqualTo("0 XOF");

        var transfer = jar.run(
                        db,
                        "transfer",
                        "--from",
                        source,
                        "--to",
                        destination,
                        "--amount",
                        "1",
                        "--currency",
                        "EUR",
                        "--rate",
                        "600.5",
                        "--rounding",
                        "HALF_EVEN",
                        "--date",
                        "2040-01-02")
                .success();
        try (var connection = openConnection();
                var statement = connection.prepareStatement("""
                        SELECT amount_minor, credited_amount_minor, exchange_rate, rounding_mode
                        FROM transfers WHERE id = ?
                        """)) {
            statement.setObject(1, UUID.fromString(transfer));
            try (var row = statement.executeQuery()) {
                assertThat(row.next()).isTrue();
                assertThat(row.getLong(1)).isEqualTo(100);
                assertThat(row.getLong(2)).isEqualTo(600);
                assertThat(row.getBigDecimal(3)).isEqualByComparingTo("600.5");
                assertThat(row.getString(4)).isEqualTo("HALF_EVEN");
            }
        }

        assertThat(jar.run(db, "transaction", "list", "--account", source).success())
                .contains("TRANSFER_OUT", "1.00");
        assertThat(jar.run(db, "transaction", "list", "--account", destination).success())
                .contains("TRANSFER_IN", "600");
        var journal = jar.run(db, "journal", "list", "--limit", "200")
                .success()
                .lines()
                .filter(line -> line.startsWith("TRANSFER\t" + transfer + "\t"))
                .toList();
        assertThat(journal)
                .hasSize(4)
                .anyMatch(line -> line.contains("DEBIT\tCURRENCY_CLEARING\t-\tEUR\t1.00"))
                .anyMatch(line -> line.contains("CREDIT\tCURRENCY_CLEARING\t-\tXOF\t600"));
        jar.run(db, "journal", "verify", "--limit", "200").success();
        assertThat(jar.run(db, "journal", "reconcile", "--account", source).success())
                .contains("\tEUR\t9.00\t9.00\t0.00");
        assertThat(jar.run(db, "journal", "reconcile", "--account", destination).success())
                .contains("\tXOF\t600\t600\t0");

        jar.run(db, "journal", "reverse", "--origin", "TRANSFER", "--id", transfer, "--reason", "Fixture reversal")
                .success();
        jar.run(db, "journal", "reverse", "--origin", "TRANSFER", "--id", transfer, "--reason", "Retry")
                .rejected(1, "already reversed");
        assertThat(jar.run(db, "journal", "reconcile", "--account", source).success())
                .contains("\tEUR\t10.00\t10.00\t0.00");
        assertThat(jar.run(db, "journal", "reconcile", "--account", destination).success())
                .contains("\tXOF\t0\t0\t0");
    }

    @Test
    void crossCurrencyReversalRollsBackOnInsufficientFundsAndCommitsOnlyOnce(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        var dataSource = dataSource();
        var accounts = new PostgreSqlAccountRepository(dataSource);
        // Order the IDs so that a failed reversal must roll back an earlier source credit.
        var sourceId = AccountId.from("99700000-0000-0000-0000-000000000001");
        var destinationId = AccountId.from("99700000-0000-0000-0000-000000000002");
        var sourceName = "ZZZ Reversal EUR";
        var destinationName = "ZZZ Reversal KWD";
        var eur = Currency.getInstance("EUR");
        var kwd = Currency.getInstance("KWD");
        assertThat(accounts.addIfNameAvailable(Account.open(sourceId, new AccountName(sourceName), eur)))
                .isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(accounts.addIfNameAvailable(Account.open(destinationId, new AccountName(destinationName), kwd)))
                .isEqualTo(RepositoryCreateResult.CREATED);
        var category = "FX Invariants Fixture";
        var date = "2043-01-01";
        jar.run(db, "category", "create", "--name", category, "--type", "INCOME")
                .success();
        jar.run(db, "category", "create", "--name", category, "--type", "EXPENSE")
                .success();
        jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        sourceName,
                        "--category",
                        category,
                        "--amount",
                        "10",
                        "--currency",
                        "EUR",
                        "--date",
                        date)
                .success();
        var transfer = UUID.fromString(jar.run(
                        db,
                        "transfer",
                        "--from",
                        sourceName,
                        "--to",
                        destinationName,
                        "--amount",
                        "4.00",
                        "--currency",
                        "EUR",
                        "--rate",
                        "0.33333",
                        "--rounding",
                        "HALF_EVEN",
                        "--date",
                        date)
                .success());
        var expense = UUID.fromString(jar.run(
                        db,
                        "expense",
                        "add",
                        "--account",
                        destinationName,
                        "--category",
                        category,
                        "--amount",
                        "0.001",
                        "--currency",
                        "KWD",
                        "--date",
                        date)
                .success());

        var sourceBefore = accounts.findById(sourceId).orElseThrow();
        var destinationBefore = accounts.findById(destinationId).orElseThrow();
        assertThat(sourceBefore.account().balance()).isEqualTo(Money.of("6.00", "EUR"));
        assertThat(destinationBefore.account().balance()).isEqualTo(Money.of("1.332", "KWD"));

        var reversals = new PostgreSqlOperationReversal(dataSource);
        var reason = new TransactionDescription("Synthetic compensation fixture");
        var originalKind = PostgreSqlOperationsJournal.Origin.TRANSFER;
        var refused = UUID.randomUUID();
        assertThat(reversals.reverse(originalKind, transfer, refused, reason))
                .isEqualTo(PostgreSqlOperationReversal.Result.INSUFFICIENT_FUNDS);
        assertThat(accounts.findById(sourceId)).contains(sourceBefore);
        assertThat(accounts.findById(destinationId)).contains(destinationBefore);
        var history = new PostgreSqlExchangeRateHistory(dataSource);
        var occurredOn = LocalDate.parse(date);
        var before = history.list(eur, kwd, occurredOn, occurredOn, 10, 0);
        assertThat(before).singleElement().satisfies(observation -> {
            assertThat(observation.transferId()).isEqualTo(transfer);
            assertThat(observation.reversalId()).isNull();
        });

        assertThat(reversals.reverse(PostgreSqlOperationsJournal.Origin.EXTERNAL, expense, UUID.randomUUID(), reason))
                .isEqualTo(PostgreSqlOperationReversal.Result.RECORDED);
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstResult = executor.submit(() -> {
                start.await();
                return reversals.reverse(originalKind, transfer, first, reason);
            });
            var secondResult = executor.submit(() -> {
                start.await();
                return reversals.reverse(originalKind, transfer, second, reason);
            });
            start.countDown();
            assertThat(java.util.List.of(firstResult.get(10, TimeUnit.SECONDS), secondResult.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(
                            PostgreSqlOperationReversal.Result.RECORDED,
                            PostgreSqlOperationReversal.Result.ALREADY_REVERSED);
        }
        var sourceAfter = accounts.findById(sourceId).orElseThrow();
        var destinationAfter = accounts.findById(destinationId).orElseThrow();
        assertThat(sourceAfter.account().balance()).isEqualTo(Money.of("10.00", "EUR"));
        assertThat(destinationAfter.account().balance()).isEqualTo(Money.of("0.000", "KWD"));
        assertThat(sourceAfter.version()).isEqualTo(sourceBefore.version() + 1);
        assertThat(destinationAfter.version()).isEqualTo(destinationBefore.version() + 2);
        assertThat(history.list(eur, kwd, occurredOn, occurredOn, 10, 0))
                .singleElement()
                .satisfies(observation -> {
                    assertThat(observation.rate()).isEqualTo(before.getFirst().rate());
                    assertThat(observation.rounding())
                            .isEqualTo(before.getFirst().rounding());
                    assertThat(observation.reversalId()).isIn(first, second);
                });
        var reconciliation = new PostgreSqlAccountReconciliation(dataSource);
        for (var name : java.util.List.of(sourceName, destinationName)) {
            assertThat(reconciliation.reconcile(new AccountName(name).normalizedKey()))
                    .singleElement()
                    .satisfies(balance -> assertThat(balance.stored()).isEqualTo(balance.journal()));
        }
    }

    @Test
    void packagedCliRetainsExactDirectionalRateHistoryAfterReversal(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        var source = "ZZZ History GBP";
        var destination = "ZZZ History JPY";
        jar.run(db, "account", "create", "--name", source, "--currency", "GBP").success();
        jar.run(db, "account", "create", "--name", destination, "--currency", "JPY")
                .success();
        jar.run(db, "category", "create", "--name", "Rate History Fixture", "--type", "INCOME")
                .success();
        jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        source,
                        "--category",
                        "Rate History Fixture",
                        "--amount",
                        "10",
                        "--currency",
                        "GBP",
                        "--date",
                        "2042-01-01")
                .success();

        jar.run(
                        Map.of(),
                        "currency",
                        "convert",
                        "--from",
                        "GBP",
                        "--to",
                        "JPY",
                        "--amount",
                        "1",
                        "--rate",
                        "160",
                        "--rounding",
                        "DOWN")
                .success();
        jar.run(
                        db,
                        "transfer",
                        "--from",
                        source,
                        "--to",
                        destination,
                        "--amount",
                        "100",
                        "--currency",
                        "GBP",
                        "--rate",
                        "160",
                        "--rounding",
                        "DOWN",
                        "--date",
                        "2042-01-01")
                .rejected(1, "Insufficient funds");
        var original = jar.run(
                        db,
                        "transfer",
                        "--from",
                        source,
                        "--to",
                        destination,
                        "--amount",
                        "1",
                        "--currency",
                        "GBP",
                        "--rate",
                        "160.000123456789",
                        "--rounding",
                        "DOWN",
                        "--date",
                        "2042-01-01")
                .success();
        var recent = jar.run(
                        db,
                        "transfer",
                        "--from",
                        source,
                        "--to",
                        destination,
                        "--amount",
                        "1",
                        "--currency",
                        "GBP",
                        "--rate",
                        "161.5",
                        "--rounding",
                        "HALF_UP",
                        "--date",
                        "2042-01-02")
                .success();
        var reversal = jar.run(
                        db,
                        "journal",
                        "reverse",
                        "--origin",
                        "TRANSFER",
                        "--id",
                        original,
                        "--reason",
                        "History fixture")
                .success();

        var history = jar.run(db, "currency", "history", "--from", "GBP", "--to", "JPY")
                .success()
                .lines()
                .toList();
        assertThat(history).hasSize(3);
        assertThat(history.get(1)).startsWith(recent + "\t2042-01-02\t").endsWith("\tGBP\tJPY\t161.5\tHALF_UP\t-");
        assertThat(history.get(2))
                .startsWith(original + "\t2042-01-01\t")
                .endsWith("\tGBP\tJPY\t160.000123456789\tDOWN\t" + reversal);
        assertThat(jar.run(db, "currency", "history", "--from", "GBP", "--to", "JPY", "--limit", "1", "--offset", "1")
                        .success()
                        .lines()
                        .skip(1))
                .containsExactly(history.get(2));
        assertThat(jar.run(
                                db,
                                "currency",
                                "history",
                                "--from",
                                "GBP",
                                "--to",
                                "JPY",
                                "--since",
                                "2042-01-02",
                                "--until",
                                "2042-01-02")
                        .success()
                        .lines()
                        .skip(1))
                .containsExactly(history.get(1));
        assertThat(jar.run(db, "currency", "history", "--from", "JPY", "--to", "GBP")
                        .success()
                        .lines())
                .hasSize(1);
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "FINANCECLI_IT_GPG", matches = ".+")
    void packagedBackupEncryptsSchemaAndCleansFailures(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        var gpg = System.getenv("FINANCECLI_IT_GPG");
        var pgDump = System.getenv("FINANCECLI_IT_PG_DUMP");
        var home = java.nio.file.Files.createDirectory(directory.resolve("keyring"));
        var uid = "FinanceCLI Backup Fixture <backup@example.invalid>";
        runBackupTool(
                home,
                gpg,
                "--homedir",
                ".",
                "--batch",
                "--pinentry-mode",
                "loopback",
                "--passphrase=",
                "--quick-generate-key",
                uid,
                "default",
                "default",
                "1d");
        var keys = runBackupTool(home, gpg, "--homedir", ".", "--batch", "--with-colons", "--list-keys", uid);
        var fingerprint = keys.lines()
                .filter(line -> line.startsWith("fpr:"))
                .findFirst()
                .orElseThrow()
                .split(":")[9];
        jar.run(db, "account", "create", "--name", "ZZZ Recovery Wallet", "--currency", "XOF")
                .success();
        jar.run(db, "category", "create", "--name", "Recovery Fixture", "--type", "INCOME")
                .success();
        jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        "ZZZ Recovery Wallet",
                        "--category",
                        "Recovery Fixture",
                        "--amount",
                        "175",
                        "--currency",
                        "XOF",
                        "--description",
                        "Synthetic restore receipt")
                .success();
        var output = directory.resolve("fixture.dump.gpg");
        var args = new String[] {
            "backup",
            "--output",
            output.toString(),
            "--pg-dump",
            pgDump,
            "--gpg",
            gpg,
            "--keyring",
            home.toString(),
            "--recipient",
            fingerprint
        };
        assertThat(jar.run(db, args).success()).isEqualTo("Encrypted backup created.");
        var encrypted = java.nio.file.Files.readAllBytes(output);
        assertThat(encrypted).isNotEmpty();
        assertThat(new String(encrypted, java.nio.charset.StandardCharsets.ISO_8859_1))
                .doesNotStartWith("PGDMP");

        var plaintext = directory.resolve("synthetic.dump");
        runBackupTool(
                directory,
                gpg,
                "--homedir",
                "keyring",
                "--batch",
                "--output",
                plaintext.getFileName().toString(),
                "--decrypt",
                output.getFileName().toString());
        var restore = Path.of(pgDump)
                .resolveSibling(
                        Path.of(pgDump).getFileName().toString().endsWith(".exe") ? "pg_restore.exe" : "pg_restore");
        assertThat(runBackupTool(directory, restore.toString(), "--list", plaintext.toString()))
                .contains(
                        "TABLE financecli accounts",
                        "TABLE DATA financecli transfers",
                        "TABLE financecli flyway_schema_history");
        verifyEncryptedBackup(jar, directory, gpg, home, output, restore, encrypted);
        restoreEncryptedBackup(jar, db, directory, gpg, home, output, restore, encrypted);

        jar.run(db, args).rejected(3, "Encrypted backup failed");
        assertThat(java.nio.file.Files.readAllBytes(output)).isEqualTo(encrypted);
        args[2] = directory.resolve("failed.dump.gpg").toString();
        args[10] = "0".repeat(40);
        jar.run(db, args).rejected(3, "Encrypted backup failed");
        assertThat(Path.of(args[2])).doesNotExist();

        args[10] = fingerprint;
        var invalidDatabase = new HashMap<>(db);
        invalidDatabase.put("FINANCECLI_DB_PASSWORD", "synthetic-wrong-password");
        var failedDump = jar.run(invalidDatabase, args);
        failedDump.rejected(3, "Encrypted backup failed");
        assertThat(failedDump.stderr()).doesNotContain("synthetic-wrong-password");
        assertThat(Path.of(args[2])).doesNotExist();
        try (var files = java.nio.file.Files.list(directory)) {
            assertThat(files.noneMatch(path -> path.getFileName().toString().startsWith(".financecli-")))
                    .isTrue();
        }
    }

    private static void restoreEncryptedBackup(
            CliJarProcess jar,
            Map<String, String> db,
            Path directory,
            String gpg,
            Path home,
            Path output,
            Path pgRestore,
            byte[] encrypted)
            throws Exception {
        var recoveryName = System.getenv("FINANCECLI_IT_RESTORE_DB");
        if (recoveryName == null) {
            return;
        }
        var recovery = new HashMap<>(db);
        recovery.put("FINANCECLI_DB_NAME", recoveryName);
        var args = new String[] {
            "restore",
            "--file",
            output.toString(),
            "--pg-restore",
            pgRestore.toString(),
            "--gpg",
            gpg,
            "--keyring",
            home.toString(),
            "--target-database",
            recoveryName,
            "--sha256",
            "0".repeat(64)
        };
        assertThat(jar.run(db, args).code()).isEqualTo(1);
        jar.run(recovery, "account", "list").rejected(3, "Storage operation failed");

        args[12] = java.util.HexFormat.of()
                .formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(encrypted));
        var trustedDigest = args[12];
        var damaged = encrypted.clone();
        damaged[damaged.length - 12] ^= 1;
        var corrupted = java.nio.file.Files.write(directory.resolve("damaged-recovery.dump.gpg"), damaged);
        args[2] = corrupted.toString();
        args[12] = java.util.HexFormat.of()
                .formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(damaged));
        var refused = jar.run(db, args);
        assertThat(refused.code()).isIn(1, 3);
        assertThat(refused.stdout()).isEmpty();
        jar.run(recovery, "account", "list").rejected(3, "Storage operation failed");
        args[2] = output.toString();
        args[12] = trustedDigest;

        var target = dataSource();
        target.setDatabaseName(recoveryName);
        try (var connection = target.getConnection();
                var lock = connection.prepareStatement("SELECT pg_advisory_lock(18594231, 101)")) {
            lock.execute();
            jar.run(db, args).rejected(1, "Recovery database must be empty and available.");
            jar.run(recovery, "account", "list").rejected(3, "Storage operation failed");
        }
        assertThat(jar.run(db, args).success()).isEqualTo("Encrypted backup restored.");
        assertThat(jar.run(recovery, "account", "balance", "--name", "ZZZ Recovery Wallet")
                        .success())
                .isEqualTo("175 XOF");
        assertThat(jar.run(recovery, "transaction", "list", "--account", "ZZZ Recovery Wallet")
                        .success())
                .contains("Synthetic restore receipt");
        assertThat(jar.run(recovery, "journal", "reconcile", "--account", "ZZZ Recovery Wallet")
                        .success())
                .contains("Discrepancies: 0.");
        assertThat(jar.run(recovery, "init").success()).contains("Migrations applied: 0.");
        jar.run(db, args).rejected(1, "Recovery database must be empty");
        args[10] = db.get("FINANCECLI_DB_NAME");
        jar.run(db, args).rejected(2, "distinct empty recovery database");
        assertThat(java.nio.file.Files.readAllBytes(output)).isEqualTo(encrypted);
    }

    private static void verifyEncryptedBackup(
            CliJarProcess jar, Path directory, String gpg, Path home, Path output, Path restore, byte[] encrypted)
            throws Exception {
        // Verification deliberately runs without any database configuration.
        var args = new String[] {
            "backup-verify",
            "--file",
            output.toString(),
            "--pg-restore",
            restore.toString(),
            "--gpg",
            gpg,
            "--keyring",
            home.toString()
        };
        assertThat(jar.run(Map.of(), args).success()).isEqualTo("Encrypted backup integrity verified.");
        var digest = java.util.HexFormat.of()
                .formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(encrypted));
        var withDigest = java.util.Arrays.copyOf(args, args.length + 2);
        withDigest[args.length] = "--sha256";
        withDigest[args.length + 1] = digest;
        assertThat(jar.run(Map.of(), withDigest).success()).isEqualTo("Encrypted backup integrity verified.");
        withDigest[args.length + 1] = "0".repeat(64);
        assertThat(jar.run(Map.of(), withDigest).code()).isEqualTo(1);

        var tampered = encrypted.clone();
        tampered[tampered.length - 12] ^= 1;
        var corrupt = java.nio.file.Files.write(directory.resolve("changed.dump.gpg"), tampered);
        var truncated = java.nio.file.Files.write(
                directory.resolve("truncated.dump.gpg"), java.util.Arrays.copyOf(encrypted, encrypted.length / 2));
        var plain = java.nio.file.Files.copy(directory.resolve("synthetic.dump"), directory.resolve("plain.dump.gpg"));
        for (var invalid : java.util.List.of(corrupt, truncated, plain)) {
            args[2] = invalid.toString();
            var result = jar.run(Map.of(), args);
            assertThat(result.code()).isIn(1, 3);
            assertThat(result.stdout()).isEmpty();
            assertThat(result.stderr()).doesNotContain(invalid.getFileName().toString(), "gpg:", "pg_restore:");
        }
        assertThat(java.nio.file.Files.readAllBytes(output)).isEqualTo(encrypted);
    }

    private static String runBackupTool(Path directory, String... arguments) throws Exception {
        var output = java.nio.file.Files.createTempFile(directory, "backup-tool-", ".out");
        var process = new ProcessBuilder(arguments)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile())
                .start();
        try {
            assertThat(process.waitFor(30, TimeUnit.SECONDS)).isTrue();
            var text = java.nio.file.Files.readString(output);
            assertThat(process.exitValue()).as(text).isZero();
            return text;
        } finally {
            process.destroyForcibly();
        }
    }

    @Test
    void packagedCliNeutralizesInvisibleTextInTerminalAndCsv(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        var account = "ZZZ Output History";
        var category = "Output History Income";
        var description = "\uFE0F＋paper\u2029receipt note";
        assertThat(jar.run(db, "account", "create", "--name", "ZZZ Export\u202e Fixture", "--currency", "XOF")
                        .success())
                .contains("ZZZ Export? Fixture")
                .doesNotContain("\u202e");
        assertThat(jar.run(db, "category", "create", "--name", "Export\u2028 Fixture", "--type", "INCOME")
                        .success())
                .contains("Export? Fixture")
                .doesNotContain("\u2028");
        jar.run(db, "account", "create", "--name", account, "--currency", "XOF").success();
        jar.run(db, "category", "create", "--name", category, "--type", "INCOME")
                .success();
        var transaction = jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        account,
                        "--category",
                        category,
                        "--amount",
                        "125",
                        "--currency",
                        "XOF",
                        "--date",
                        "2046-01-01")
                .success();
        // Seed the stored value through JDBC to keep launcher argument processing outside this assertion.
        try (var connection = openConnection();
                var statement =
                        connection.prepareStatement("UPDATE external_transactions SET description = ? WHERE id = ?")) {
            statement.setString(1, description);
            statement.setObject(2, UUID.fromString(transaction));
            assertThat(statement.executeUpdate()).isEqualTo(1);
        }
        assertThat(jar.run(db, "transaction", "list", "--account", account)
                        .success()
                        .lines())
                .singleElement()
                .satisfies(line ->
                        assertThat(line).endsWith("\uFE0F＋paper?receipt note").doesNotContain("\u2029"));

        var csv = directory.resolve("output-safety.csv");
        jar.run(db, "export", "--format", "csv", "--account", account, "--output", csv.toString())
                .success();
        assertThat(java.nio.file.Files.readString(csv))
                .contains("'\uFE0F＋paper receipt note")
                .doesNotContain("\u2029");

        var json = directory.resolve("output-safety.json");
        jar.run(db, "export", "--format", "json", "--account", account, "--output", json.toString())
                .success();
        assertThat(java.nio.file.Files.readString(json)).contains(description);
    }

    @Test
    void packagedCliKeepsPunctuationLiteralAcrossImportSearchAndMatching(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        var account = "ZZZ O'Reilly Wallet";
        var other = "ZZZ OReilly Wallet";
        var category = "Reader's Receipts";
        var description = "Editor's \"copy\" \\ 100%";
        jar.run(db, "account", "create", "--name", account, "--currency", "XOF").success();
        jar.run(db, "account", "create", "--name", other, "--currency", "XOF").success();
        jar.run(db, "category", "create", "--name", category, "--type", "INCOME")
                .success();

        var csv = directory.resolve("literal-values.csv");
        var quotedDescription = "\"" + description.replace("\"", "\"\"") + "\"";
        java.nio.file.Files.writeString(
                csv,
                "kind,category,amount,currency,date,description\n" + "INCOME," + category + ",125,XOF,2045-01-02,"
                        + quotedDescription + "\n");
        assertThat(jar.run(db, "import", "--account", account, "--file", csv.toString())
                        .success())
                .isEqualTo("Imported transactions: 1");

        var transaction = jar.run(
                        db,
                        "transaction",
                        "search",
                        "--account",
                        account,
                        "--category",
                        category,
                        "--from",
                        "2045-01-02",
                        "--to",
                        "2045-01-02",
                        "--sort",
                        "AMOUNT_ASC")
                .success()
                .lines()
                .filter(line -> line.endsWith(description))
                .findFirst()
                .orElseThrow();
        var transactionId = transaction.split("\t", 2)[0];
        assertThat(jar.run(db, "transaction", "match", "--account", account, "--file", csv.toString())
                        .success()
                        .lines())
                .contains("2\tMATCHED\t" + transactionId);
        var noMatch = jar.run(db, "transaction", "match", "--account", other, "--file", csv.toString());
        assertThat(noMatch.code()).isEqualTo(1);
        assertThat(noMatch.stdout().lines()).contains("2\tUNMATCHED\t-");
        assertThat(jar.run(db, "account", "balance", "--name", account).success())
                .isEqualTo("125 XOF");
        assertThat(jar.run(db, "account", "balance", "--name", other).success()).isEqualTo("0 XOF");
    }

    @Test
    void packagedAuditLogsToStderrWithoutDisclosingFinancialArguments(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var config = Map.of("FINANCECLI_AUDIT", "true");
        var conversion = jar.run(
                config,
                "currency",
                "convert",
                "--from",
                "EUR",
                "--to",
                "XOF",
                "--amount",
                "12.50",
                "--rate",
                "600",
                "--rounding",
                "DOWN");
        assertThat(conversion.code()).isZero();
        assertThat(conversion.stdout().strip()).isEqualTo("7500 XOF");
        assertThat(conversion.stderr().lines()).singleElement().satisfies(event -> {
            assertThat(event)
                    .contains(
                            "audit timestamp=", "action=finance-cli.currency.convert", "outcome=success", "exit_code=0")
                    .doesNotContain("12.50", "7500", "EUR", "XOF");
        });
        var rejected = jar.run(config, "transfer", "--from", "synthetic private account");
        assertThat(rejected.code()).isEqualTo(2);
        assertThat(rejected.stderr())
                .contains("action=cli.parse outcome=invalid_input exit_code=2")
                .doesNotContain("synthetic private account");
        assertThat(jar.run(config, "account", "list").stderr())
                .contains("action=finance-cli.account.list outcome=failure exit_code=3");
        assertThat(jar.run(config, "help", "account").stderr()).isEmpty();
    }

    @Test
    void packagedCliSeparatesHelpAndRedactedDiagnostics(@TempDir Path directory) throws Exception {
        CliJarProcess jar = new CliJarProcess(directory);
        assertThat(jar.run(Map.of(), "help", "export").success())
                .contains("export --format csv", "export --format json");
        assertThat(jar.run(Map.of(), "--no-color", "help", "transaction", "search")
                        .success())
                .contains("Usage: finance-cli transaction search", "--min-amount")
                .doesNotContain("\u001b");
        var invalid = jar.run(Map.of(), "category", "create", "--name", "fixture", "--type", "private-marker");
        invalid.rejected(2, "Invalid arguments");
        assertThat(invalid.stderr()).doesNotContain("private-marker");
        jar.run(Map.of(), "account", "list").rejected(3, "Configure FINANCECLI_DB_NAME");
        jar.run(Map.of(), "init").rejected(3, "Configure FINANCECLI_DB_NAME");
        var invalidDatabase = new HashMap<>(cliDatabaseConfiguration());
        invalidDatabase.put("FINANCECLI_DB_PASSWORD", "synthetic-invalid-password");
        var failedInit = jar.run(invalidDatabase, "init");
        failedInit.rejected(3, "Database initialization failed");
        assertThat(failedInit.stderr().strip())
                .isEqualTo("Database initialization failed. Check PostgreSQL access and migration history.");
        jar.run(
                        Map.of(),
                        "report",
                        "forecast",
                        "--baseline-from",
                        "2026-01-01",
                        "--baseline-to",
                        "2026-01-31",
                        "--from",
                        "2026-01-31",
                        "--to",
                        "2026-02-28")
                .rejected(2, "Invalid arguments");
    }

    private static Map<String, String> cliDatabaseConfiguration() {
        PGSimpleDataSource source = dataSource();
        assertThat(source.getServerNames()).hasSize(1);
        assertThat(source.getServerNames()[0]).isIn("127.0.0.1", "localhost");
        int port = source.getPortNumbers()[0];
        return Map.of(
                "FINANCECLI_DB_NAME",
                source.getDatabaseName(),
                "FINANCECLI_DB_USER",
                USERNAME,
                "FINANCECLI_DB_PASSWORD",
                PASSWORD,
                "FINANCECLI_DB_PORT",
                Integer.toString(port == 0 ? 5432 : port));
    }

    @Test
    void installsTheVersionedFinancialSchemaAndIndexes() throws SQLException {
        try (Connection connection = openConnection();
                PreparedStatement tables = connection.prepareStatement("SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = 'financecli' "
                        + "AND table_name IN ('accounts', 'categories', 'external_transactions', "
                        + "'transfers', 'budgets', 'savings_goals', "
                        + "'savings_contributions', 'recurring_rules', 'flyway_schema_history')");
                ResultSet tableResult = tables.executeQuery()) {
            assertThat(tableResult.next()).isTrue();
            assertThat(tableResult.getInt(1)).isEqualTo(9);
        }

        try (Connection connection = openConnection();
                PreparedStatement indexes =
                        connection.prepareStatement("SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'financecli' "
                                + "AND indexname IN ('external_transactions_account_history_idx', "
                                + "'external_transactions_category_history_idx', 'transfers_source_history_idx', "
                                + "'transfers_destination_history_idx')");
                ResultSet indexResult = indexes.executeQuery()) {
            assertThat(indexResult.next()).isTrue();
            assertThat(indexResult.getInt(1)).isEqualTo(4);
        }
    }

    @Test
    void validatesEveryDeclaredConstraintAndExactHistoryIndexDefinition() throws SQLException {
        try (Connection connection = openConnection();
                PreparedStatement constraints = connection.prepareStatement("""
                        SELECT contype, COUNT(*)
                        FROM pg_constraint constraint_definition
                        JOIN pg_namespace namespace
                          ON namespace.oid = constraint_definition.connamespace
                        WHERE namespace.nspname = 'financecli'
                          AND constraint_definition.conrelid IN (
                              'accounts'::regclass, 'categories'::regclass,
                              'external_transactions'::regclass, 'transfers'::regclass, 'budgets'::regclass,
                              'savings_goals'::regclass, 'savings_contributions'::regclass,
                              'recurring_rules'::regclass)
                          AND constraint_definition.contype IN ('p', 'u', 'f', 'c')
                          AND constraint_definition.convalidated
                        GROUP BY contype
                        """);
                ResultSet constraintResult = constraints.executeQuery()) {
            Map<String, Integer> counts = new HashMap<>();
            while (constraintResult.next()) {
                counts.put(constraintResult.getString(1), constraintResult.getInt(2));
            }
            assertThat(counts).containsExactlyInAnyOrderEntriesOf(Map.of("p", 8, "u", 6, "f", 8, "c", 33));
        }

        try (Connection connection = openConnection();
                PreparedStatement indexes = connection.prepareStatement("""
                        SELECT indexname, indexdef
                        FROM pg_indexes
                        WHERE schemaname = 'financecli'
                          AND indexname IN (
                              'external_transactions_account_history_idx',
                              'external_transactions_category_history_idx',
                              'transfers_source_history_idx',
                              'transfers_destination_history_idx')
                        """);
                ResultSet indexResult = indexes.executeQuery()) {
            Map<String, String> definitions = new HashMap<>();
            while (indexResult.next()) {
                definitions.put(indexResult.getString("indexname"), indexResult.getString("indexdef"));
            }
            assertThat(definitions)
                    .hasSize(4)
                    .allSatisfy((name, definition) ->
                            assertThat(definition).as(name).contains("occurred_on DESC", "recorded_at DESC", "id"));
            assertThat(definitions.get("external_transactions_account_history_idx"))
                    .contains("(account_id,");
            assertThat(definitions.get("external_transactions_category_history_idx"))
                    .contains("(category_id,");
            assertThat(definitions.get("transfers_source_history_idx")).contains("(source_account_id,");
            assertThat(definitions.get("transfers_destination_history_idx")).contains("(destination_account_id,");
        }
    }

    @Test
    void historyIndexesAreEligibleForTheirOrderedLookupPlans() throws SQLException {
        try (Connection connection = openConnection();
                Statement settings = connection.createStatement()) {
            settings.execute("SET enable_seqscan = off");
            assertPlanUses(
                    connection,
                    "SELECT id FROM external_transactions "
                            + "WHERE account_id = '00000000-0000-0000-0000-000000000001' "
                            + "ORDER BY occurred_on DESC, recorded_at DESC, id",
                    "external_transactions_account_history_idx");
            assertPlanUses(
                    connection,
                    "SELECT id FROM external_transactions "
                            + "WHERE category_id = '00000000-0000-0000-0000-000000000011' "
                            + "ORDER BY occurred_on DESC, recorded_at DESC, id",
                    "external_transactions_category_history_idx");
            assertPlanUses(
                    connection,
                    "SELECT id FROM transfers "
                            + "WHERE source_account_id = '00000000-0000-0000-0000-000000000001' "
                            + "ORDER BY occurred_on DESC, recorded_at DESC, id",
                    "transfers_source_history_idx");
            assertPlanUses(
                    connection,
                    "SELECT id FROM transfers "
                            + "WHERE destination_account_id = '00000000-0000-0000-0000-000000000002' "
                            + "ORDER BY occurred_on DESC, recorded_at DESC, id",
                    "transfers_destination_history_idx");
        }
    }

    @Test
    void enforcesCoreFinancialConstraints() throws SQLException {
        try (Connection connection = openConnection()) {
            assertSqlState(
                    connection,
                    "INSERT INTO accounts "
                            + "(id, display_name, normalized_name, currency_code, "
                            + "currency_fraction_digits, balance_minor) "
                            + "VALUES ('10000000-0000-0000-0000-000000000001', 'Invalid', 'invalid', 'xof', 0, 0)",
                    "23514");
            assertSqlState(
                    connection,
                    "INSERT INTO accounts "
                            + "(id, display_name, normalized_name, currency_code, "
                            + "currency_fraction_digits, balance_minor) "
                            + "VALUES ('10000000-0000-0000-0000-000000000002', 'Invalid', 'invalid-two', 'XOF', 0, -1)",
                    "23514");
            assertSqlState(
                    connection,
                    "INSERT INTO categories (id, display_name, normalized_name, category_type) "
                            + "VALUES ('20000000-0000-0000-0000-000000000001', 'Invalid', 'invalid', 'OTHER')",
                    "23514");
        }
    }

    @Test
    void enforcesCrossEntityCurrencyCategoryAndTransferConstraints() throws SQLException {
        try (Connection connection = openConnection();
                Statement setup = connection.createStatement()) {
            setup.execute("""
                    INSERT INTO accounts
                        (id, display_name, normalized_name, currency_code,
                         currency_fraction_digits, balance_minor)
                    VALUES
                        ('90000000-0000-0000-0000-000000000001', 'Constraint source',
                         'constraint source', 'XOF', 0, 1000),
                        ('90000000-0000-0000-0000-000000000002', 'Constraint destination',
                         'constraint destination', 'XOF', 0, 0)
                    """);
            setup.execute("""
                    INSERT INTO categories (id, display_name, normalized_name, category_type)
                    VALUES ('91000000-0000-0000-0000-000000000001',
                            'Constraint income', 'constraint income', 'INCOME')
                    """);

            assertSqlState(connection, """
                    INSERT INTO external_transactions
                        (id, account_id, category_id, transaction_kind, amount_minor,
                         currency_code, currency_fraction_digits, occurred_on, recorded_at)
                    VALUES
                        ('92000000-0000-0000-0000-000000000001',
                         '90000000-0000-0000-0000-000000000001',
                         '91000000-0000-0000-0000-000000000001',
                         'INCOME', 1, 'USD', 2, DATE '2026-03-01', TIMESTAMPTZ '2026-03-01T00:00:00Z')
                    """, "23503");
            assertSqlState(connection, """
                    INSERT INTO external_transactions
                        (id, account_id, category_id, transaction_kind, amount_minor,
                         currency_code, currency_fraction_digits, occurred_on, recorded_at)
                    VALUES
                        ('92000000-0000-0000-0000-000000000002',
                         '90000000-0000-0000-0000-000000000001',
                         '91000000-0000-0000-0000-000000000001',
                         'EXPENSE', 1, 'XOF', 0, DATE '2026-03-01', TIMESTAMPTZ '2026-03-01T00:00:00Z')
                    """, "23503");
            assertSqlState(connection, """
                    INSERT INTO transfers
                        (id, source_account_id, destination_account_id, amount_minor,
                         currency_code, currency_fraction_digits, occurred_on, recorded_at)
                    VALUES
                        ('93000000-0000-0000-0000-000000000001',
                         '90000000-0000-0000-0000-000000000001',
                         '90000000-0000-0000-0000-000000000001',
                         1, 'XOF', 0, DATE '2026-03-01', TIMESTAMPTZ '2026-03-01T00:00:00Z')
                    """, "23514");
            assertSqlState(connection, """
                    INSERT INTO transfers
                        (id, source_account_id, destination_account_id, amount_minor,
                         currency_code, currency_fraction_digits, occurred_on, recorded_at)
                    VALUES
                        ('93000000-0000-0000-0000-000000000002',
                         '90000000-0000-0000-0000-000000000001',
                         '90000000-0000-0000-0000-000000000002',
                         1, 'USD', 2, DATE '2026-03-01', TIMESTAMPTZ '2026-03-01T00:00:00Z')
                    """, "23503");
        }
    }

    @Test
    void repositoriesRoundTripDomainObjectsAndTranslateCreationConflicts() {
        PostgreSqlAccountRepository accounts = new PostgreSqlAccountRepository(dataSource());
        PostgreSqlCategoryRepository categories = new PostgreSqlCategoryRepository(dataSource());
        Account account = Account.open(
                        new AccountId(UUID.fromString("30000000-0000-0000-0000-000000000001")),
                        new AccountName("Mobile Money"),
                        java.util.Currency.getInstance("XOF"))
                .credit(Money.of("1250", "XOF"));
        Account duplicateName = Account.open(
                new AccountId(UUID.fromString("30000000-0000-0000-0000-000000000002")),
                new AccountName("MOBILE MONEY"),
                java.util.Currency.getInstance("XOF"));
        Account duplicateId =
                Account.open(account.id(), new AccountName("Wallet"), java.util.Currency.getInstance("XOF"));
        Category income = new Category(
                new CategoryId(UUID.fromString("40000000-0000-0000-0000-000000000001")),
                new CategoryName("Other"),
                CategoryType.INCOME);
        Category duplicateIncome = new Category(
                new CategoryId(UUID.fromString("40000000-0000-0000-0000-000000000002")),
                new CategoryName("OTHER"),
                CategoryType.INCOME);
        Category expense = new Category(
                new CategoryId(UUID.fromString("40000000-0000-0000-0000-000000000003")),
                new CategoryName("Other"),
                CategoryType.EXPENSE);

        assertThat(accounts.addIfNameAvailable(account)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(accounts.addIfNameAvailable(duplicateName)).isEqualTo(RepositoryCreateResult.NAME_CONFLICT);
        assertThat(accounts.addIfNameAvailable(duplicateId)).isEqualTo(RepositoryCreateResult.IDENTIFIER_CONFLICT);
        assertThat(accounts.findById(account.id())).contains(new VersionedAccount(account, 0));
        assertThat(accounts.findById(duplicateName.id())).isEmpty();

        assertThat(categories.addIfNameAvailable(income)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(categories.addIfNameAvailable(duplicateIncome)).isEqualTo(RepositoryCreateResult.NAME_CONFLICT);
        assertThat(categories.addIfNameAvailable(expense)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(categories.addIfNameAvailable(
                        new Category(income.id(), new CategoryName("Salary"), CategoryType.INCOME)))
                .isEqualTo(RepositoryCreateResult.IDENTIFIER_CONFLICT);
        assertThat(categories.findById(income.id())).contains(income);
        assertThat(categories.findById(expense.id())).contains(expense);
        assertThat(categories.findById(duplicateIncome.id())).isEmpty();
    }

    @Test
    void financialUnitOfWorkCommitsHistoryAndBalancesAtomically() throws SQLException {
        PostgreSqlAccountRepository accounts = new PostgreSqlAccountRepository(dataSource());
        PostgreSqlCategoryRepository categories = new PostgreSqlCategoryRepository(dataSource());
        PostgreSqlFinancialUnitOfWork unit = new PostgreSqlFinancialUnitOfWork(dataSource());
        Account source = Account.open(
                        new AccountId(UUID.fromString("50000000-0000-0000-0000-000000000001")),
                        new AccountName("Transfer source"),
                        java.util.Currency.getInstance("XOF"))
                .credit(Money.of("10000", "XOF"));
        Account destination = Account.open(
                new AccountId(UUID.fromString("50000000-0000-0000-0000-000000000002")),
                new AccountName("Transfer destination"),
                java.util.Currency.getInstance("XOF"));
        Category salary = new Category(
                new CategoryId(UUID.fromString("60000000-0000-0000-0000-000000000001")),
                new CategoryName("Salary integration"),
                CategoryType.INCOME);
        Transaction income = Transaction.income(
                new TransactionId(UUID.fromString("70000000-0000-0000-0000-000000000001")),
                source.id(),
                Money.of("500", "XOF"),
                salary,
                LocalDate.parse("2026-01-15"),
                Instant.parse("2026-01-15T10:15:30Z"),
                TransactionDescription.empty());

        assertThat(accounts.addIfNameAvailable(source)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(accounts.addIfNameAvailable(destination)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(categories.addIfNameAvailable(salary)).isEqualTo(RepositoryCreateResult.CREATED);
        Account credited = source.apply(income);
        assertThat(unit.recordExternalTransaction(income, new VersionedAccount(source, 0), credited))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
        assertThat(accounts.findById(source.id())).contains(new VersionedAccount(credited, 1));

        Transaction duplicate = Transaction.income(
                income.id(),
                source.id(),
                Money.of("100", "XOF"),
                salary,
                income.occurredOn(),
                income.recordedAt(),
                TransactionDescription.empty());
        assertThat(unit.recordExternalTransaction(
                        duplicate, new VersionedAccount(credited, 1), credited.apply(duplicate)))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(accounts.findById(source.id())).contains(new VersionedAccount(credited, 1));

        TransferResult transfer = Transfer.execute(
                new TransferId(UUID.fromString("70000000-0000-0000-0000-000000000002")),
                credited,
                destination,
                Money.of("2500", "XOF"),
                income.occurredOn(),
                income.recordedAt(),
                new TransactionDescription("Internal move"));
        assertThat(unit.recordTransfer(
                        transfer, new VersionedAccount(credited, 1), new VersionedAccount(destination, 0)))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
        assertThat(accounts.findById(source.id())).contains(new VersionedAccount(transfer.source(), 2));
        assertThat(accounts.findById(destination.id())).contains(new VersionedAccount(transfer.destination(), 1));

        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT (SELECT COUNT(*) FROM external_transactions WHERE account_id = ?),
                               (SELECT COUNT(*) FROM transfers WHERE source_account_id = ?)
                        """)) {
            statement.setObject(1, source.id().value());
            statement.setObject(2, source.id().value());
            try (ResultSet result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getLong(1)).isEqualTo(1);
                assertThat(result.getLong(2)).isEqualTo(1);
            }
        }
    }

    @Test
    void queryRepositoriesReturnDeterministicAccountPagesAndUnifiedHistory() {
        PostgreSqlAccountRepository accounts = new PostgreSqlAccountRepository(dataSource());
        PostgreSqlCategoryRepository categories = new PostgreSqlCategoryRepository(dataSource());
        PostgreSqlFinancialUnitOfWork unit = new PostgreSqlFinancialUnitOfWork(dataSource());
        PostgreSqlAccountQueryRepository accountQueries = new PostgreSqlAccountQueryRepository(dataSource());
        PostgreSqlTransactionQueryRepository transactionQueries =
                new PostgreSqlTransactionQueryRepository(dataSource());
        Account source = Account.open(
                        new AccountId(UUID.fromString("80000000-0000-0000-0000-000000000001")),
                        new AccountName("AAA Query zulu"),
                        java.util.Currency.getInstance("XOF"))
                .credit(Money.of("5000", "XOF"));
        Account destination = Account.open(
                new AccountId(UUID.fromString("80000000-0000-0000-0000-000000000002")),
                new AccountName("AAA Query alpha"),
                java.util.Currency.getInstance("XOF"));
        Category incomeCategory = new Category(
                new CategoryId(UUID.fromString("81000000-0000-0000-0000-000000000001")),
                new CategoryName("Query income"),
                CategoryType.INCOME);
        LocalDate occurredOn = LocalDate.parse("2026-02-20");
        Instant recordedAt = Instant.parse("2026-02-20T10:00:00Z");
        Transaction income = Transaction.income(
                new TransactionId(UUID.fromString("82000000-0000-0000-0000-000000000001")),
                source.id(),
                Money.of("100", "XOF"),
                incomeCategory,
                occurredOn,
                recordedAt,
                TransactionDescription.empty());

        assertThat(accounts.addIfNameAvailable(source)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(accounts.addIfNameAvailable(destination)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(categories.addIfNameAvailable(incomeCategory)).isEqualTo(RepositoryCreateResult.CREATED);
        Account credited = source.apply(income);
        assertThat(unit.recordExternalTransaction(income, new VersionedAccount(source, 0), credited))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
        TransferResult transfer = Transfer.execute(
                new TransferId(UUID.fromString("82000000-0000-0000-0000-000000000002")),
                credited,
                destination,
                Money.of("250", "XOF"),
                occurredOn,
                recordedAt.plusSeconds(1),
                new TransactionDescription("Query move"));
        assertThat(unit.recordTransfer(
                        transfer, new VersionedAccount(credited, 1), new VersionedAccount(destination, 0)))
                .isEqualTo(PersistenceCommitResult.COMMITTED);

        assertThat(accountQueries.findAccounts(new ListAccountsQuery(0, 2)))
                .extracting(account -> account.name().value())
                .containsExactly("AAA Query alpha", "AAA Query zulu");

        SearchTransactionsQuery allSourceHistory = new SearchTransactionsQuery(
                source.id(),
                Optional.of(occurredOn),
                Optional.of(occurredOn),
                Optional.empty(),
                Optional.empty(),
                0,
                10);
        assertThat(transactionQueries.searchTransactions(allSourceHistory))
                .extracting(entry -> entry.kind())
                .containsExactly(TransactionEntryKind.TRANSFER_OUT, TransactionEntryKind.INCOME);
        assertThat(transactionQueries.searchTransactions(new SearchTransactionsQuery(
                        source.id(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.of(incomeCategory.id()),
                        Optional.empty(),
                        0,
                        10)))
                .extracting(entry -> entry.id())
                .containsExactly(income.id().value());
        assertThat(transactionQueries.searchTransactions(new SearchTransactionsQuery(
                        destination.id(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.of(TransactionEntryKind.TRANSFER_IN),
                        0,
                        1)))
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.id()).isEqualTo(transfer.transfer().id().value());
                    assertThat(entry.description().value()).isEqualTo("Query move");
                });
    }

    @Test
    void reconcilesMaterializedBalancesFromCompleteFinancialHistory() throws SQLException {
        PostgreSqlAccountRepository accounts = new PostgreSqlAccountRepository(dataSource());
        PostgreSqlCategoryRepository categories = new PostgreSqlCategoryRepository(dataSource());
        PostgreSqlFinancialUnitOfWork unit = new PostgreSqlFinancialUnitOfWork(dataSource());
        Account source = Account.open(
                new AccountId(UUID.fromString("94000000-0000-0000-0000-000000000001")),
                new AccountName("Reconciliation source"),
                java.util.Currency.getInstance("XOF"));
        Account destination = Account.open(
                new AccountId(UUID.fromString("94000000-0000-0000-0000-000000000002")),
                new AccountName("Reconciliation destination"),
                java.util.Currency.getInstance("XOF"));
        Category incomeCategory = new Category(
                new CategoryId(UUID.fromString("94100000-0000-0000-0000-000000000001")),
                new CategoryName("Reconciliation income"),
                CategoryType.INCOME);
        Category expenseCategory = new Category(
                new CategoryId(UUID.fromString("94100000-0000-0000-0000-000000000002")),
                new CategoryName("Reconciliation expense"),
                CategoryType.EXPENSE);
        LocalDate occurredOn = LocalDate.parse("2026-03-10");
        Instant recordedAt = Instant.parse("2026-03-10T10:00:00Z");

        assertThat(accounts.addIfNameAvailable(source)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(accounts.addIfNameAvailable(destination)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(categories.addIfNameAvailable(incomeCategory)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(categories.addIfNameAvailable(expenseCategory)).isEqualTo(RepositoryCreateResult.CREATED);

        Transaction income = Transaction.income(
                new TransactionId(UUID.fromString("94200000-0000-0000-0000-000000000001")),
                source.id(),
                Money.of("1000", "XOF"),
                incomeCategory,
                occurredOn,
                recordedAt,
                TransactionDescription.empty());
        Account afterIncome = source.apply(income);
        assertThat(unit.recordExternalTransaction(income, new VersionedAccount(source, 0), afterIncome))
                .isEqualTo(PersistenceCommitResult.COMMITTED);

        Transaction expense = Transaction.expense(
                new TransactionId(UUID.fromString("94200000-0000-0000-0000-000000000002")),
                source.id(),
                Money.of("100", "XOF"),
                expenseCategory,
                occurredOn,
                recordedAt.plusSeconds(1),
                TransactionDescription.empty());
        Account afterExpense = afterIncome.apply(expense);
        assertThat(unit.recordExternalTransaction(expense, new VersionedAccount(afterIncome, 1), afterExpense))
                .isEqualTo(PersistenceCommitResult.COMMITTED);

        TransferResult transfer = Transfer.execute(
                new TransferId(UUID.fromString("94200000-0000-0000-0000-000000000003")),
                afterExpense,
                destination,
                Money.of("250", "XOF"),
                occurredOn,
                recordedAt.plusSeconds(2),
                TransactionDescription.empty());
        assertThat(unit.recordTransfer(
                        transfer, new VersionedAccount(afterExpense, 2), new VersionedAccount(destination, 0)))
                .isEqualTo(PersistenceCommitResult.COMMITTED);

        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        WITH movements AS (
                            SELECT account_id,
                                   CASE transaction_kind WHEN 'INCOME' THEN amount_minor ELSE -amount_minor END delta
                            FROM external_transactions
                            UNION ALL
                            SELECT source_account_id, -amount_minor FROM transfers
                            UNION ALL
                            SELECT destination_account_id, amount_minor FROM transfers
                        )
                        SELECT account.balance_minor, COALESCE(SUM(movement.delta), 0) reconstructed_balance
                        FROM accounts account
                        LEFT JOIN movements movement ON movement.account_id = account.id
                        WHERE account.id IN (?, ?)
                        GROUP BY account.id, account.balance_minor
                        ORDER BY account.id
                        """)) {
            statement.setObject(1, source.id().value());
            statement.setObject(2, destination.id().value());
            try (ResultSet result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getLong("balance_minor")).isEqualTo(650);
                assertThat(result.getLong("reconstructed_balance")).isEqualTo(650);
                assertThat(result.next()).isTrue();
                assertThat(result.getLong("balance_minor")).isEqualTo(250);
                assertThat(result.getLong("reconstructed_balance")).isEqualTo(250);
                assertThat(result.next()).isFalse();
            }
        }
    }

    @Test
    void competingOppositeCrossCurrencyTransfersCommitExactlyOneCompleteOperation(@TempDir Path directory)
            throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        var leftName = new AccountName("ZZZ Concurrent EUR");
        var rightName = new AccountName("ZZZ Concurrent KWD");
        var income = "FX Concurrent Fixture";
        jar.run(db, "account", "create", "--name", leftName.value(), "--currency", "EUR")
                .success();
        jar.run(db, "account", "create", "--name", rightName.value(), "--currency", "KWD")
                .success();
        jar.run(db, "category", "create", "--name", income, "--type", "INCOME").success();
        jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        leftName.value(),
                        "--category",
                        income,
                        "--amount",
                        "100",
                        "--currency",
                        "EUR",
                        "--date",
                        "2048-01-01")
                .success();
        jar.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        rightName.value(),
                        "--category",
                        income,
                        "--amount",
                        "100",
                        "--currency",
                        "KWD",
                        "--date",
                        "2048-01-01")
                .success();

        var source = dataSource();
        var accounts = new PostgreSqlAccountRepository(source);
        var left = accounts.findById(accounts.findByName(leftName).orElseThrow().id())
                .orElseThrow();
        var right = accounts.findById(
                        accounts.findByName(rightName).orElseThrow().id())
                .orElseThrow();
        var date = LocalDate.parse("2048-01-02");
        var instant = Instant.parse("2048-01-02T12:00:00Z");
        var forward = competingTransfer(left, right, "12.34", "0.3333", date, instant);
        var backward = competingTransfer(right, left, "5.123", "2.3333", date, instant);
        var unit = new PostgreSqlFinancialUnitOfWork(source);

        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        TransferResult winner;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                ready.countDown();
                start.await();
                return unit.recordTransfer(forward, left, right);
            });
            var second = executor.submit(() -> {
                ready.countDown();
                start.await();
                return unit.recordTransfer(backward, right, left);
            });
            boolean bothReady = ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            assertThat(bothReady).isTrue();
            var firstResult = first.get(10, TimeUnit.SECONDS);
            var secondResult = second.get(10, TimeUnit.SECONDS);
            assertThat(java.util.List.of(firstResult, secondResult))
                    .containsExactlyInAnyOrder(PersistenceCommitResult.COMMITTED, PersistenceCommitResult.CONFLICT);
            winner = firstResult == PersistenceCommitResult.COMMITTED ? forward : backward;
        }

        var sourceVersion = winner == forward ? left.version() : right.version();
        var destinationVersion = winner == forward ? right.version() : left.version();
        assertThat(accounts.findById(winner.source().id()))
                .contains(new VersionedAccount(winner.source(), sourceVersion + 1));
        assertThat(accounts.findById(winner.destination().id()))
                .contains(new VersionedAccount(winner.destination(), destinationVersion + 1));
        try (var connection = openConnection();
                var statement = connection.prepareStatement("SELECT id FROM transfers WHERE id IN (?, ?)")) {
            statement.setObject(1, forward.transfer().id().value());
            statement.setObject(2, backward.transfer().id().value());
            try (var rows = statement.executeQuery()) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getObject(1, UUID.class))
                        .isEqualTo(winner.transfer().id().value());
                assertThat(rows.next()).isFalse();
            }
        }
        var reconcile = new PostgreSqlAccountReconciliation(source);
        for (var name : java.util.List.of(leftName, rightName)) {
            assertThat(reconcile.reconcile(name.normalizedKey()))
                    .singleElement()
                    .satisfies(row -> assertThat(row.difference().isZero()).isTrue());
        }
    }

    private static TransferResult competingTransfer(
            VersionedAccount source,
            VersionedAccount destination,
            String amount,
            String rate,
            LocalDate date,
            Instant instant) {
        var quote = new io.github.bambino48.financecli.domain.model.ExchangeRate(
                source.account().currency(), destination.account().currency(), new java.math.BigDecimal(rate));
        return Transfer.execute(
                new TransferId(UUID.randomUUID()),
                source.account(),
                destination.account(),
                Money.of(amount, quote.source().getCurrencyCode()),
                date,
                instant,
                TransactionDescription.empty(),
                new Transfer.Conversion(quote, java.math.RoundingMode.HALF_EVEN));
    }

    @Test
    void rejectsCorruptCurrencyPrecisionWithoutChangingTheStoredRow(@TempDir Path directory) throws Exception {
        var jar = new CliJarProcess(directory);
        var db = cliDatabaseConfiguration();
        var name = "ZZZ Corrupt Precision";
        jar.run(db, "account", "create", "--name", name, "--currency", "XOF").success();
        try (var connection = openConnection();
                var tamper = connection.prepareStatement(
                        "UPDATE accounts SET currency_fraction_digits = 2 WHERE normalized_name = ?");
                var probe = connection.prepareStatement(
                        "SELECT currency_fraction_digits, balance_minor, version FROM accounts "
                                + "WHERE normalized_name = ?");
                var repair = connection.prepareStatement(
                        "UPDATE accounts SET currency_fraction_digits = 0 WHERE normalized_name = ?")) {
            var key = new AccountName(name).normalizedKey();
            tamper.setString(1, key);
            probe.setString(1, key);
            repair.setString(1, key);
            assertThat(tamper.executeUpdate()).isEqualTo(1);
            try {
                var invalid = jar.run(db, "account", "balance", "--name", name);
                assertThat(invalid.code()).isEqualTo(3);
                assertThat(invalid.stdout()).isEmpty();
                assertThat(invalid.stderr()).doesNotContain(name, "currency_fraction_digits");
                try (var row = probe.executeQuery()) {
                    assertThat(row.next()).isTrue();
                    assertThat(row.getInt(1)).isEqualTo(2);
                    assertThat(row.getLong(2)).isZero();
                    assertThat(row.getLong(3)).isZero();
                }
            } finally {
                assertThat(repair.executeUpdate()).isEqualTo(1);
            }
        }
        assertThat(jar.run(db, "account", "balance", "--name", name).success()).isEqualTo("0 XOF");
    }

    @Test
    void concurrentWritesAgainstOneExpectedVersionCommitExactlyOnce() throws Exception {
        PostgreSqlAccountRepository accounts = new PostgreSqlAccountRepository(dataSource());
        PostgreSqlCategoryRepository categories = new PostgreSqlCategoryRepository(dataSource());
        PostgreSqlFinancialUnitOfWork unit = new PostgreSqlFinancialUnitOfWork(dataSource());
        Account account = Account.open(
                new AccountId(UUID.fromString("95000000-0000-0000-0000-000000000001")),
                new AccountName("Concurrent account"),
                java.util.Currency.getInstance("XOF"));
        Category category = new Category(
                new CategoryId(UUID.fromString("95100000-0000-0000-0000-000000000001")),
                new CategoryName("Concurrent income"),
                CategoryType.INCOME);
        assertThat(accounts.addIfNameAvailable(account)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(categories.addIfNameAvailable(category)).isEqualTo(RepositoryCreateResult.CREATED);

        Transaction first = Transaction.income(
                new TransactionId(UUID.fromString("95200000-0000-0000-0000-000000000001")),
                account.id(),
                Money.of("100", "XOF"),
                category,
                LocalDate.parse("2026-03-11"),
                Instant.parse("2026-03-11T10:00:00Z"),
                TransactionDescription.empty());
        Transaction second = Transaction.income(
                new TransactionId(UUID.fromString("95200000-0000-0000-0000-000000000002")),
                account.id(),
                Money.of("200", "XOF"),
                category,
                first.occurredOn(),
                first.recordedAt().plusSeconds(1),
                TransactionDescription.empty());
        VersionedAccount expected = new VersionedAccount(account, 0);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstResult = executor.submit(() -> {
                ready.countDown();
                start.await();
                return unit.recordExternalTransaction(first, expected, account.apply(first));
            });
            var secondResult = executor.submit(() -> {
                ready.countDown();
                start.await();
                return unit.recordExternalTransaction(second, expected, account.apply(second));
            });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            assertThat(java.util.List.of(firstResult.get(5, TimeUnit.SECONDS), secondResult.get(5, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(PersistenceCommitResult.COMMITTED, PersistenceCommitResult.CONFLICT);
        }

        VersionedAccount persisted = accounts.findById(account.id()).orElseThrow();
        assertThat(persisted.version()).isEqualTo(1);
        assertThat(persisted.account().balance().amount())
                .isIn(Money.of("100", "XOF").amount(), Money.of("200", "XOF").amount());
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT COUNT(*) FROM external_transactions WHERE account_id = ?")) {
            statement.setObject(1, account.id().value());
            try (ResultSet result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getLong(1)).isEqualTo(1);
            }
        }
    }

    @Test
    void connectsWithARestrictedRoleAndDedicatedSchema() throws SQLException {
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT current_user, current_schema(), rolsuper, rolcreatedb, rolcreaterole "
                                + "FROM pg_roles WHERE rolname = current_user");
                ResultSet result = statement.executeQuery()) {
            assertThat(result.next()).isTrue();
            assertThat(result.getString("current_user")).isEqualTo(USERNAME);
            assertThat(result.getString("current_schema")).isEqualTo("financecli");
            assertThat(result.getBoolean("rolsuper")).isFalse();
            assertThat(result.getBoolean("rolcreatedb")).isFalse();
            assertThat(result.getBoolean("rolcreaterole")).isFalse();
        }
    }

    @Test
    void roundTripsSignedBigintBoundaries() throws SQLException {
        try (Connection connection = openConnection();
                Statement schema = connection.createStatement()) {
            schema.execute("CREATE TEMP TABLE money_probe (id UUID PRIMARY KEY, amount_minor BIGINT NOT NULL)");
            try (PreparedStatement insert =
                            connection.prepareStatement("INSERT INTO money_probe (id, amount_minor) VALUES (?, ?)");
                    PreparedStatement select =
                            connection.prepareStatement("SELECT amount_minor FROM money_probe ORDER BY amount_minor")) {
                insert.setObject(1, UUID.fromString("00000000-0000-0000-0000-000000000001"));
                insert.setLong(2, Long.MIN_VALUE);
                insert.addBatch();
                insert.setObject(1, UUID.fromString("00000000-0000-0000-0000-000000000002"));
                insert.setLong(2, Long.MAX_VALUE);
                insert.addBatch();
                assertThat(insert.executeBatch()).containsExactly(1, 1);

                try (ResultSet result = select.executeQuery()) {
                    assertThat(result.next()).isTrue();
                    assertThat(result.getLong(1)).isEqualTo(Long.MIN_VALUE);
                    assertThat(result.next()).isTrue();
                    assertThat(result.getLong(1)).isEqualTo(Long.MAX_VALUE);
                    assertThat(result.next()).isFalse();
                }
            }
        }
    }

    @Test
    void rollsBackAnIncompleteWriteSet() throws SQLException {
        try (Connection connection = openConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE TEMP TABLE rollback_probe (value INTEGER NOT NULL)");
            connection.setAutoCommit(false);
            statement.executeUpdate("INSERT INTO rollback_probe (value) VALUES (1)");
            connection.rollback();

            try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM rollback_probe")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getLong(1)).isZero();
            }
        }
    }

    @Test
    void enforcesBoundedRowLockWaiting() throws SQLException {
        try (Connection setup = openConnection();
                Statement statement = setup.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS lock_probe");
            statement.execute("CREATE TABLE lock_probe (id UUID PRIMARY KEY, version BIGINT NOT NULL)");
            statement.execute("INSERT INTO lock_probe VALUES ('00000000-0000-0000-0000-000000000001', 0)");
        }

        try (Connection holder = openConnection();
                Connection contender = openConnection()) {
            holder.setAutoCommit(false);
            contender.setAutoCommit(false);
            try (Statement holderStatement = holder.createStatement();
                    Statement contenderStatement = contender.createStatement()) {
                holderStatement
                        .executeQuery("SELECT version FROM lock_probe FOR UPDATE")
                        .close();
                contenderStatement.execute("SET LOCAL lock_timeout = '250ms'");

                assertThatExceptionOfType(SQLException.class)
                        .isThrownBy(() -> contenderStatement.executeQuery("SELECT version FROM lock_probe FOR UPDATE"))
                        .extracting(SQLException::getSQLState)
                        .isEqualTo("55P03");
            } finally {
                contender.rollback();
                holder.rollback();
            }
        } finally {
            try (Connection cleanup = openConnection();
                    Statement statement = cleanup.createStatement()) {
                statement.execute("DROP TABLE IF EXISTS lock_probe");
            }
        }
    }

    private static Connection openConnection() throws SQLException {
        return DriverManager.getConnection(JDBC_URL, USERNAME, PASSWORD);
    }

    private static PGSimpleDataSource dataSource() {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(JDBC_URL);
        dataSource.setUser(USERNAME);
        dataSource.setPassword(PASSWORD);
        return dataSource;
    }

    private static void assertSqlState(Connection connection, String sql, String expectedSqlState) {
        assertThatExceptionOfType(SQLException.class)
                .isThrownBy(() -> {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.executeUpdate();
                    }
                })
                .extracting(SQLException::getSQLState)
                .isEqualTo(expectedSqlState);
    }

    private static void assertPlanUses(Connection connection, String sql, String expectedIndex) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("EXPLAIN (COSTS OFF) " + sql)) {
            StringBuilder plan = new StringBuilder();
            while (result.next()) {
                plan.append(result.getString(1)).append(System.lineSeparator());
            }
            assertThat(plan).as("query plan").contains(expectedIndex);
        }
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required integration-test environment variable: " + name);
        }
        return value;
    }
}
