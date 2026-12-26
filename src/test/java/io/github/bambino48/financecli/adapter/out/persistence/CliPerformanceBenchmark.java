package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.postgresql.ds.PGSimpleDataSource;

/** Explicitly selected end-to-end benchmark for a disposable loopback database. */
class CliPerformanceBenchmark {
    private static final int SAMPLES = 5;

    @Test
    void measuresPackagedCliWithGrowingSyntheticHistory(@TempDir Path temporary) throws Exception {
        var name = required("FINANCECLI_PERF_DB_NAME");
        if (!name.matches("financecli_perf_[a-z0-9_]{1,40}")) {
            throw new IllegalArgumentException("Use a disposable database named financecli_perf_<suffix>.");
        }
        var user = required("FINANCECLI_PERF_DB_USER");
        var password = required("FINANCECLI_PERF_DB_PASSWORD");
        int port = Integer.parseInt(required("FINANCECLI_PERF_DB_PORT"));
        var source = new PGSimpleDataSource();
        source.setServerNames(new String[] {"127.0.0.1"});
        source.setPortNumbers(new int[] {port});
        source.setDatabaseName(name);
        source.setUser(user);
        source.setPassword(password);
        source.setConnectTimeout(5);
        source.setSocketTimeout(20);

        var output = Path.of(System.getProperty("financecli.it.jar"))
                .toAbsolutePath()
                .resolveSibling("performance-samples.csv");
        Files.deleteIfExists(output);
        var configuration = Map.of(
                "FINANCECLI_DB_NAME",
                name,
                "FINANCECLI_DB_USER",
                user,
                "FINANCECLI_DB_PASSWORD",
                password,
                "FINANCECLI_DB_PORT",
                Integer.toString(port));
        var cli = new CliJarProcess(temporary);
        var samples = new ArrayList<String>();
        samples.add("workload,rows,sample,elapsed_ms");
        try (var connection = source.getConnection()) {
            verifyEmptyDatabase(connection);
            assertThat(cli.run(configuration, "init").success()).contains("Database schema is ready.");
            connection.setSchema("financecli");
            createFixtures(connection);
            System.out.println("PostgreSQL " + connection.getMetaData().getDatabaseProductVersion());
            measure(
                    cli,
                    Map.of(),
                    "version",
                    0,
                    result -> assertThat(result).startsWith("FinanceCLI "),
                    samples,
                    "--version");
            int previous = 0;
            for (int count : new int[] {10_000, 100_000}) {
                addTransactions(connection, previous, count);
                previous = count;
                measure(
                        cli,
                        configuration,
                        "search",
                        count,
                        result -> {
                            assertThat(result.lines())
                                    .hasSize(50)
                                    .allMatch(line -> line.contains("\tEXPENSE\t40 XOF\t"));
                        },
                        samples,
                        "transaction",
                        "search",
                        "--account",
                        "Synthetic Cash",
                        "--category",
                        "Synthetic Expense",
                        "--kind",
                        "EXPENSE",
                        "--from",
                        "2025-01-01",
                        "--to",
                        "2025-12-31",
                        "--limit",
                        "50");
                measure(
                        cli,
                        configuration,
                        "cash-flow",
                        count,
                        result -> assertThat(result.lines())
                                .contains("XOF\t%d\t%d\t%d".formatted(50L * count, 20L * count, 30L * count)),
                        samples,
                        "cash-flow",
                        "--from",
                        "2025-01-01",
                        "--to",
                        "2025-12-31");
                measure(
                        cli,
                        configuration,
                        "journal-reconcile",
                        count,
                        result -> assertThat(result).contains("Accounts checked: 1. Discrepancies: 0."),
                        samples,
                        "journal",
                        "reconcile");
            }
        }
        Files.write(output, samples);
    }

    private static void verifyEmptyDatabase(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
                var rows = statement.executeQuery("""
                        SELECT NOT (rolsuper OR rolcreatedb OR rolcreaterole) AS restricted,
                            NOT EXISTS (
                                SELECT FROM pg_namespace
                                WHERE nspname NOT IN ('public', 'information_schema') AND nspname NOT LIKE 'pg_%'
                            ) AND NOT EXISTS (
                                SELECT FROM pg_class WHERE relnamespace = 'public'::regnamespace
                            ) AS empty
                        FROM pg_roles WHERE rolname = current_user
                        """)) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getBoolean("restricted"))
                    .as("restricted benchmark role")
                    .isTrue();
            assertThat(rows.getBoolean("empty"))
                    .as("empty benchmark database before init")
                    .isTrue();
        }
    }

    private static void createFixtures(Connection connection) throws SQLException {
        try (var sql = connection.createStatement()) {
            sql.executeUpdate("""
                    INSERT INTO accounts (id, display_name, normalized_name, currency_code, currency_fraction_digits)
                    VALUES ('79000000-0000-0000-0000-000000000001', 'Synthetic Cash', 'synthetic cash', 'XOF', 0)
                    """);
            sql.executeUpdate("""
                    INSERT INTO categories (id, display_name, normalized_name, category_type)
                    VALUES ('79000000-0000-0000-0000-000000000002', 'Synthetic Income', 'synthetic income', 'INCOME'),
                           ('79000000-0000-0000-0000-000000000003', 'Synthetic Expense', 'synthetic expense', 'EXPENSE')
                    """);
        }
    }

    private static void addTransactions(Connection connection, int previous, int count) throws SQLException {
        connection.setAutoCommit(false);
        try (var insert = connection.prepareStatement("""
                INSERT INTO external_transactions (
                  id, account_id, category_id, transaction_kind, amount_minor,
                  currency_code, currency_fraction_digits, occurred_on, recorded_at, description)
                SELECT md5(i::text)::uuid, '79000000-0000-0000-0000-000000000001',
                    CASE i % 2 WHEN 0 THEN '79000000-0000-0000-0000-000000000002'
                        ELSE '79000000-0000-0000-0000-000000000003' END::uuid,
                    CASE i % 2 WHEN 0 THEN 'INCOME' ELSE 'EXPENSE' END,
                    CASE i % 2 WHEN 0 THEN 100 ELSE 40 END,
                    'XOF', 0, DATE '2025-01-01' + (i % 365),
                    TIMESTAMPTZ '2025-12-31 12:00:00+00', 'Synthetic entry ' || i
                FROM generate_series(?, ?) AS series(i)
                """);
                var balance = connection.prepareStatement("UPDATE accounts SET balance_minor = ?, version = ?")) {
            insert.setInt(1, previous + 1);
            insert.setInt(2, count);
            assertThat(insert.executeUpdate()).isEqualTo(count - previous);
            balance.setLong(1, 30L * count);
            balance.setInt(2, count);
            assertThat(balance.executeUpdate()).isEqualTo(1);
            connection.commit();
        } catch (SQLException | RuntimeException | AssertionError failure) {
            connection.rollback();
            throw failure;
        } finally {
            connection.setAutoCommit(true);
        }
        try (var statement = connection.createStatement()) {
            statement.execute("ANALYZE accounts, categories, external_transactions");
        }
    }

    private static void measure(
            CliJarProcess cli,
            Map<String, String> configuration,
            String workload,
            int rows,
            Consumer<String> check,
            List<String> samples,
            String... arguments)
            throws Exception {
        check.accept(cli.run(configuration, arguments).success());
        for (int sample = 1; sample <= SAMPLES; sample++) {
            long start = System.nanoTime();
            var result = cli.run(configuration, arguments);
            double elapsed = (System.nanoTime() - start) / 1_000_000.0;
            check.accept(result.success());
            samples.add(String.format(Locale.ROOT, "%s,%d,%d,%.3f", workload, rows, sample, elapsed));
        }
    }

    private static String required(String key) {
        var value = System.getenv(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Set " + key + " for the synthetic benchmark.");
        }
        return value;
    }
}
