# FinanceCLI — Milestone 03 local distribution

This snapshot includes the Java CLI and its PostgreSQL adapters. The archive contains the executable `finance-cli.jar`, this guide, and the project license. Dependency notices and licenses are retained inside the JAR.

The CLI provides monthly budgets, savings goals, recurring transaction rules, financial reports and transaction exports.

## Start

Extract the archive and open a terminal in the extracted directory. Use Java 25.

```text
java -jar finance-cli.jar --version
java -jar finance-cli.jar --no-color help transaction search
```

Help and version work offline. Financial commands require a local PostgreSQL server with the `financecli` schema. Supply the database name, role and password through `FINANCECLI_DB_NAME`, `FINANCECLI_DB_USER` and `FINANCECLI_DB_PASSWORD`. Set `FINANCECLI_DB_PORT` if it differs from 5432. Use a dedicated role and keep the password out of command arguments.

On a fresh local database, have the administrator create the `financecli` schema and assign it to the dedicated role for migrations. Set the environment variables above, with an explicit port for the following example, then open `jshell --class-path finance-cli.jar` and run:

```java
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlMigrationManager;
var env = System.getenv();
var url = "jdbc:postgresql://127.0.0.1:" + env.get("FINANCECLI_DB_PORT") + "/" + env.get("FINANCECLI_DB_NAME");
new PostgreSqlMigrationManager(url, env.get("FINANCECLI_DB_USER"), env.get("FINANCECLI_DB_PASSWORD")).migrateAndValidate();
/exit
```

The migration manager verifies Flyway history. Use the migration path above while the CLI `init` command remains pending.
Run the same procedure on existing installations to apply V002 before using budget commands.
Apply V003 before using savings commands.
Apply V004 before using recurring commands.

```text
java -jar finance-cli.jar account create --name Cash --currency XOF
java -jar finance-cli.jar category create --name Salary --type INCOME
java -jar finance-cli.jar income add --account Cash --category Salary --amount 1000 --currency XOF
java -jar finance-cli.jar transaction list --account Cash
```

Exit codes are `0` for success, `1` for a rejected operation, `2` for invalid arguments and `3` for a technical failure. Diagnostics go to stderr.

## Reports and exports

```text
java -jar finance-cli.jar category create --name Transport --type EXPENSE
java -jar finance-cli.jar budget create --category Transport --amount 50000 --period monthly
java -jar finance-cli.jar budget list
java -jar finance-cli.jar budget status
```

```text
java -jar finance-cli.jar savings create --name Laptop --target 350000 --currency XOF
java -jar finance-cli.jar savings contribute --goal <goal-id> --amount 25000
java -jar finance-cli.jar savings contributions --goal <goal-id>
java -jar finance-cli.jar savings status
```

Replace `<goal-id>` with the identifier returned by `savings create`. Contributions track progress independently of account balances.

```text
java -jar finance-cli.jar recurring create --account Cash --category Salary --kind INCOME --amount 1000 --start 2026-01-31 --frequency MONTHLY
java -jar finance-cli.jar recurring list
java -jar finance-cli.jar recurring run --rule <rule-id> --through 2026-03-31
```

Replace `<rule-id>` with the identifier returned by `recurring create`. Run a rule explicitly to post
scheduled occurrences. Continue a bounded batch with the reported `--from-index`, or replay it safely.

```text
java -jar finance-cli.jar dashboard
java -jar finance-cli.jar cash-flow --from 2026-01-01 --to 2026-01-31
java -jar finance-cli.jar report monthly --month 2026-01
java -jar finance-cli.jar report annual --year 2026
java -jar finance-cli.jar help report expenses-by-category
java -jar finance-cli.jar help report compare
java -jar finance-cli.jar help report forecast
```

Use an existing directory you control for exports. The filesystem must support hard links and POSIX permissions or ACLs. Export files are private to the owner, and the CLI refuses to replace an existing destination. Each export accepts up to 10,000 entries. Use inclusive `--from` and `--to` dates to narrow the result.

```text
java -jar finance-cli.jar export --format csv --account Cash --output exports/cash.csv
java -jar finance-cli.jar export --format json --account Cash --output exports/cash.json
```

The CSV export prefixes spreadsheet formula markers in descriptions. When inspecting CSV files in a spreadsheet, import descriptions as text, particularly if you plan to save and reopen the file. [OWASP CSV Injection](https://community.owasp.org/attacks/CSV_Injection)

In JSON, amounts are decimal strings and transfers have a null category.
