# FinanceCLI 0.3.0 — Milestone 05 distribution

The archive bundles the Java 25 executable, this guide and the project license.

## Start or upgrade

Extract the ZIP after comparing its SHA-256 with the accompanying checksum. Open a terminal in
the extracted folder and run `java -jar finance-cli.jar --version`.

Provision a local PostgreSQL database and a dedicated login role. Set `FINANCECLI_DB_NAME`,
`FINANCECLI_DB_USER` and `FINANCECLI_DB_PASSWORD` in the process environment. Set
`FINANCECLI_DB_PORT` if PostgreSQL uses a port other than 5432. The role needs permission to
create the `financecli` schema on a fresh database or ownership of the existing migrated schema.

Run `java -jar finance-cli.jar init` to apply pending migrations and validate the Flyway history.
An installation from 0.1.0 receives V005 through V007. Keep a database backup before upgrading.
Use `java -jar finance-cli.jar journal reconcile` to inspect any differences after the upgrade.
A legacy opening balance without corresponding operation evidence can produce a discrepancy.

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
