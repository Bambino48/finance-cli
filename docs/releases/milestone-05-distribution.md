# FinanceCLI 0.3.0 — Milestone 05 distribution

The archive bundles the Java 25 executable, this guide and the project license.

## Platform launchers

Install Java 25 for your operating system and CPU architecture. The archives
include the application JAR and launchers. Both launchers use `JAVA_HOME`
when set and otherwise use `java` from `PATH`.

| Platform | Archive | Command from the extracted directory |
| --- | --- | --- |
| Windows | `finance-cli-<version>-distribution.zip` | `.\finance-cli.cmd --version` |
| Linux | `finance-cli-<version>-distribution.tar.gz` | `./finance-cli --version` |
| macOS | `finance-cli-<version>-distribution.tar.gz` | `./finance-cli --version` |

Extract the tarball with `tar -xzf` to retain the executable permission.
The same tarball serves Linux and macOS. PostgreSQL setup is described below.

## Install and initialize

Compare the archive SHA-256 with the value obtained from a trusted release
channel before extraction. On Windows, use `Get-FileHash -Algorithm SHA256`.
On Linux, use `sha256sum`. On macOS, use `shasum -a 256`.

Extract the archive, open a terminal in the extracted folder and run
`java -jar finance-cli.jar --version`. This command works before PostgreSQL
is configured.

Use a dedicated database on a local PostgreSQL server listening on
`127.0.0.1`. In an administrator's `psql` session, provision a fresh
database and a restricted login. The password prompt avoids putting a
password in the SQL example.

```sql
CREATE ROLE financecli_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE;
\password financecli_app
CREATE DATABASE financecli_demo OWNER financecli_app;
```

Set the following variables in the terminal that will run FinanceCLI.

| Variable | Example or purpose |
| --- | --- |
| `FINANCECLI_DB_NAME` | `financecli_demo` |
| `FINANCECLI_DB_USER` | `financecli_app` |
| `FINANCECLI_DB_PASSWORD` | Password assigned at the prompt |
| `FINANCECLI_DB_PORT` | Optional. Defaults to `5432`. |

On Windows PowerShell:

```powershell
$env:FINANCECLI_DB_NAME = 'financecli_demo'
$env:FINANCECLI_DB_USER = 'financecli_app'
$env:FINANCECLI_DB_PASSWORD = Read-Host -MaskInput 'PostgreSQL password'
```

On Linux or macOS, in Bash:

```bash
export FINANCECLI_DB_NAME=financecli_demo
export FINANCECLI_DB_USER=financecli_app
read -r -s -p 'PostgreSQL password: ' FINANCECLI_DB_PASSWORD
printf '\n'
export FINANCECLI_DB_PASSWORD
```

## First session on a fresh database

The following examples use fictional transactions. Run them in order from the
extracted folder. `init` creates the FinanceCLI schema and applies its migrations.

```text
java -jar finance-cli.jar init
java -jar finance-cli.jar account create --name "Demo Cash" --currency XOF
java -jar finance-cli.jar category create --name "Demo Salary" --type INCOME
java -jar finance-cli.jar category create --name "Demo Transport" --type EXPENSE
java -jar finance-cli.jar income add --account "Demo Cash" --category "Demo Salary" --amount 10000 --currency XOF --date 2026-01-10
java -jar finance-cli.jar expense add --account "Demo Cash" --category "Demo Transport" --amount 2500 --currency XOF --date 2026-01-11
java -jar finance-cli.jar account balance --name "Demo Cash"
java -jar finance-cli.jar transaction search --account "Demo Cash" --kind EXPENSE --from 2026-01-01 --to 2026-01-31
java -jar finance-cli.jar cash-flow --from 2026-01-01 --to 2026-01-31
java -jar finance-cli.jar journal reconcile
```

The balance is `7500 XOF`. The filtered search shows the transport expense
and reconciliation reports zero discrepancies. Use fresh account and category
names or a fresh database to repeat the session.

## Upgrade and troubleshooting

Back up the database before an upgrade, then run `init` and
`journal reconcile`. An installation from 0.1.0 receives migrations V005
through V007. An opening balance without corresponding operation evidence
can produce a discrepancy.

Run any command with `--help` for its option definitions. If a storage command
returns exit code 3, check that PostgreSQL is listening on loopback, that the
database settings are present in the current shell and that `init` succeeded.
Check the export directory and choose a new filename if an export destination
already exists.

## Journal, imports and exchange rates

```text
java -jar finance-cli.jar journal list
java -jar finance-cli.jar journal verify
java -jar finance-cli.jar journal reconcile
java -jar finance-cli.jar journal reverse --origin TRANSFER --id <transfer-id> --reason "Wrong account"
java -jar finance-cli.jar import --account Cash --file imports/transactions.csv
java -jar finance-cli.jar transaction match --account Cash --file imports/transactions.csv
java -jar finance-cli.jar currency list
java -jar finance-cli.jar transfer --from EuroWallet --to Cash --amount 10.00 --currency EUR --rate 655.957 --rounding HALF_EVEN
java -jar finance-cli.jar currency history --from EUR --to XOF
```

The import and matching commands accept UTF-8 CSV with a header of
`kind,category,amount,currency,date,description`, up to 1 MiB or 1,000 data rows.
Import requires existing categories and rejects duplicates without posting a partial batch.
Matching reads active history and reports unique, missing and ambiguous matches.
Use `--help` on each command to see its options.

FinanceCLI records a cross-currency transfer with its two amounts, rate and rounding mode
in a single transaction. The journal balances each currency through a clearing account.
A reversal links back to the original operation and uses its posted amounts. It can be
refused if the receiving account can no longer return the original credit. Rate history
retains the original evidence even after a successful reversal.

Budgets, savings, recurring rules, reports and CSV/JSON exports from the previous milestone
remain available. Exit codes are 0 for success, 1 for a rejected operation, 2 for invalid
arguments and 3 for a technical failure.

## Security, backup and recovery

Set `FINANCECLI_AUDIT=true` to emit audit events to standard error. Protect any
redirected audit log with local access controls. Keep imports, exports and the
live PostgreSQL storage on appropriately protected volumes. CSV output neutralizes
spreadsheet formula prefixes, but exports remain confidential data.

Install GnuPG and PostgreSQL client tools compatible with your server. Use trusted
absolute executable paths and a dedicated GnuPG home. Verify the backup recipient's
fingerprint and keep recovery identities separately under restricted custody.

```text
java -jar finance-cli.jar backup --output backups/finance.dump.gpg --pg-dump "<pg_dump path>" --gpg "<gpg path>" --keyring "<backup GnuPG home>" --recipient "<verified fingerprint>"
java -jar finance-cli.jar backup-verify --file backups/finance.dump.gpg --pg-restore "<pg_restore path>" --gpg "<gpg path>" --keyring "<recovery GnuPG home>"
java -jar finance-cli.jar restore --file backups/finance.dump.gpg --target-database finance_recovery --sha256 "<trusted digest>" --pg-restore "<pg_restore path>" --gpg "<gpg path>" --keyring "<recovery GnuPG home>"
```

Create the backup output directory beforehand. Record the backup SHA-256 in a trusted
inventory at creation. Backups cover the FinanceCLI schema, so keep separate recovery
procedures for PostgreSQL roles, grants and other schemas. The CLI verifies encrypted
archive readability before recovery.

Restore only a trusted archive into a distinct, empty database on loopback. Keep
`FINANCECLI_DB_NAME` set to the source database name while running `restore`. Then point
a separate CLI environment at the recovered database and run `init`, `journal verify`
and `journal reconcile`. Verify expected balances, transaction history and database
permissions before allowing writes. Keep the original database available until cutover
has been validated.
