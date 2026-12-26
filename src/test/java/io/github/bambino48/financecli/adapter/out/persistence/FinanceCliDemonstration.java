package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.postgresql.ds.PGSimpleDataSource;

/** Opt-in terminal demonstration on a dedicated, fresh database. */
class FinanceCliDemonstration {
    @Test
    void runsSyntheticStatementAndCrossCurrencyScenarios(@TempDir Path directory) throws Exception {
        var database = required("FINANCECLI_DEMO_DB_NAME");
        assertThat(database).matches("financecli_demo_[a-z0-9_]+");
        var user = required("FINANCECLI_DEMO_DB_USER");
        var password = required("FINANCECLI_DEMO_DB_PASSWORD");
        int port = Integer.parseInt(required("FINANCECLI_DEMO_DB_PORT"));
        var source = new PGSimpleDataSource();
        source.setServerNames(new String[] {"127.0.0.1"});
        source.setPortNumbers(new int[] {port});
        source.setDatabaseName(database);
        source.setUser(user);
        source.setPassword(password);
        source.setConnectTimeout(5);
        try (var connection = source.getConnection();
                var query = connection.createStatement();
                var result = query.executeQuery("SELECT to_regnamespace('financecli') IS NULL AS fresh")) {
            assertThat(result.next() && result.getBoolean("fresh"))
                    .as("fresh demonstration database")
                    .isTrue();
        }
        var db = Map.of(
                "FINANCECLI_DB_NAME",
                database,
                "FINANCECLI_DB_USER",
                user,
                "FINANCECLI_DB_PASSWORD",
                password,
                "FINANCECLI_DB_PORT",
                Integer.toString(port));
        var cli = new CliJarProcess(directory);
        var input = directory.resolve("synthetic-statement.csv");
        try (var fixture = FinanceCliDemonstration.class.getResourceAsStream("/demo/synthetic-statement.csv")) {
            assertThat(fixture).isNotNull();
            Files.copy(fixture, input);
        }
        var exports = Files.createDirectory(directory.resolve("exports"));
        assertThat(cli.run(db, "init").success()).contains("Migrations applied: 7.");
        cli.run(db, "account", "create", "--name", "Demo Cash", "--currency", "XOF")
                .success();
        cli.run(db, "account", "create", "--name", "Demo Euro", "--currency", "EUR")
                .success();
        cli.run(db, "category", "create", "--name", "Demo Stipend", "--type", "INCOME")
                .success();
        cli.run(db, "category", "create", "--name", "Demo Travel", "--type", "EXPENSE")
                .success();

        String[] importCommand = {"import", "--account", "Demo Cash", "--file", input.toString()};
        assertThat(cli.run(db, importCommand).success()).isEqualTo("Imported transactions: 2");
        assertThat(cli.run(db, "transaction", "match", "--account", "Demo Cash", "--file", input.toString())
                        .success()
                        .lines()
                        .skip(1))
                .hasSize(2)
                .allMatch(line -> line.contains("\tMATCHED\t"));
        cli.run(db, importCommand).rejected(1, "No CSV rows were imported");
        assertThat(cli.run(db, "account", "balance", "--name", "Demo Cash").success())
                .isEqualTo("15000 XOF");
        var export = exports.resolve("demo-cash.json");
        cli.run(db, "export", "--format", "json", "--account", "Demo Cash", "--output", export.toString())
                .success();
        assertThat(Files.readString(export)).contains("Synthetic stipend", "Synthetic bus fare");
        System.out.println("Statement: two matched rows, duplicate rejected, 15000 XOF, JSON export verified.");

        cli.run(
                        db,
                        "income",
                        "add",
                        "--account",
                        "Demo Euro",
                        "--category",
                        "Demo Stipend",
                        "--amount",
                        "25.00",
                        "--currency",
                        "EUR",
                        "--date",
                        "2026-01-12")
                .success();
        var transfer = cli.run(
                        db,
                        "transfer",
                        "--from",
                        "Demo Euro",
                        "--to",
                        "Demo Cash",
                        "--amount",
                        "10.00",
                        "--currency",
                        "EUR",
                        "--rate",
                        "650.125",
                        "--rounding",
                        "HALF_EVEN",
                        "--date",
                        "2026-01-13")
                .success();
        assertThat(cli.run(db, "account", "balance", "--name", "Demo Euro").success())
                .isEqualTo("15.00 EUR");
        assertThat(cli.run(db, "account", "balance", "--name", "Demo Cash").success())
                .isEqualTo("21501 XOF");
        assertThat(cli.run(db, "currency", "history", "--from", "EUR", "--to", "XOF")
                        .success())
                .contains("650.125", "HALF_EVEN");
        cli.run(db, "journal", "reverse", "--origin", "TRANSFER", "--id", transfer, "--reason", "Synthetic correction")
                .success();
        assertThat(cli.run(db, "account", "balance", "--name", "Demo Euro").success())
                .isEqualTo("25.00 EUR");
        assertThat(cli.run(db, "account", "balance", "--name", "Demo Cash").success())
                .isEqualTo("15000 XOF");
        assertThat(cli.run(db, "journal", "reconcile").success()).contains("Accounts checked: 2. Discrepancies: 0.");
        System.out.println("FX: quoted rate retained, balances restored by reversal, zero discrepancies.");
    }

    private static String required(String key) {
        var value = System.getenv(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Set " + key + " to use the synthetic demonstration database.");
        }
        return value;
    }
}
