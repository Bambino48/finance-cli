# FinanceCLI — Milestone 02 local distribution

This snapshot includes the Java CLI and its PostgreSQL adapters. The archive contains the executable `finance-cli.jar`, this guide, and the project license. Dependency notices and licenses are retained inside the JAR.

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

```text
java -jar finance-cli.jar account create --name Cash --currency XOF
java -jar finance-cli.jar category create --name Salary --type INCOME
java -jar finance-cli.jar income add --account Cash --category Salary --amount 1000 --currency XOF
java -jar finance-cli.jar transaction list --account Cash
```

Exit codes are `0` for success, `1` for a rejected operation, `2` for invalid arguments and `3` for a technical failure. Diagnostics go to stderr.
