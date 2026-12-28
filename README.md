# FinanceCLI

[![CI on main](https://github.com/Bambino48/finance-cli/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Bambino48/finance-cli/actions/workflows/ci.yml)

[Project roadmap](docs/ROADMAP.md) · [Published releases](https://github.com/Bambino48/finance-cli/releases)

FinanceCLI is a secure, extensible command-line application for managing personal finances locally. It is being built as part of the Software Engineering Masterclass portfolio.

> [!IMPORTANT]
> The CLI supports account management, category creation, income, expenses, internal transfers, and transaction history.

## Run the CLI

To build the local distribution, run the Maven Wrapper with `clean verify`. Extract the resulting
`target/finance-cli-0.4.0-distribution.zip` on Windows or use the matching `.tar.gz` archive on Linux and macOS. Follow the [installation and first-session guide](docs/releases/milestone-06-distribution.md). The sections below cover the rest of the CLI workflows.

With Java 25, build and run the executable JAR from PowerShell:

```powershell
.\mvnw.cmd --batch-mode clean verify
java -jar target/finance-cli-0.4.0-cli.jar --help
java -jar target/finance-cli-0.4.0-cli.jar --version
java -jar target/finance-cli-0.4.0-cli.jar --no-color help transaction search
```

These commands require no PostgreSQL connection or credentials.
Use `help COMMAND SUBCOMMAND` or append `--help` to see the options and a runnable example.
Use `--no-color` to disable ANSI styling in help.

Account operations use PostgreSQL on `127.0.0.1`. Provision a database and a dedicated login role
before running FinanceCLI. Set `FINANCECLI_DB_NAME`, `FINANCECLI_DB_USER` and
`FINANCECLI_DB_PASSWORD` in the process environment. Set `FINANCECLI_DB_PORT` if PostgreSQL uses
a port other than 5432. Run `init` to apply pending Flyway migrations and verify the schema history.
The role can create the `financecli` schema if it has database CREATE permission. Alternatively,
have the database administrator create the schema and assign ownership to the migration role.
Re-run `init` when upgrading FinanceCLI.

```powershell
java -jar target/finance-cli-0.4.0-cli.jar init
java -jar target/finance-cli-0.4.0-cli.jar account create --name Cash --currency XOF
java -jar target/finance-cli-0.4.0-cli.jar account list --limit 20 --offset 0
java -jar target/finance-cli-0.4.0-cli.jar account balance --name cash
java -jar target/finance-cli-0.4.0-cli.jar category create --name Transport --type EXPENSE
```

Category creation uses the same PostgreSQL configuration as account operations. Choose `INCOME` or `EXPENSE` explicitly. Names are unique within each type after normalization.

Create the account and matching categories before recording transactions:

```powershell
java -jar target/finance-cli-0.4.0-cli.jar category create --name Salary --type INCOME
java -jar target/finance-cli-0.4.0-cli.jar income add --account Cash --category Salary --amount 250000 --currency XOF
java -jar target/finance-cli-0.4.0-cli.jar expense add --account Cash --category Transport --amount 2500 --currency XOF
```

Both commands print the transaction ID. Use `--date YYYY-MM-DD` to supply the financial date or omit it to use today's date in UTC. Use `--description` to add a note.

With two existing accounts in the same currency, transfer funds by name:

```powershell
java -jar target/finance-cli-0.4.0-cli.jar transfer --from Cash --to Wallet --amount 500 --currency XOF
```

The command prints the transfer ID and accepts the same optional date and description.

Run `init` to apply migration `V006` before using a build that supports cross-currency transfers.
Use `--currency` for the source currency and provide both the rate (destination units per source
unit) and the rounding mode. The destination currency comes from the destination account.

```powershell
java -jar target/finance-cli-0.4.0-cli.jar transfer --from EuroWallet --to Cash --amount 10.00 --currency EUR --rate 655.957 --rounding HALF_EVEN
```

The command stores the exact source and rounded destination amounts and rejects a destination
amount that rounds to zero. History and exports show each account's own amount. The journal
balances through a currency clearing account for each currency, and a reversal uses the original
posted amounts.

Run `init` to apply migration `V007` before browsing recorded exchange rates.

```powershell
java -jar target/finance-cli-0.4.0-cli.jar currency history --from EUR --to XOF --since 2026-01-01 --until 2026-12-31
```

The history lists posted rates for that direction, newest financial dates first. Each row shows
the exact applied rate, rounding mode, original transfer ID and any linked reversal ID.
Date bounds are inclusive. Use `--limit` and `--offset` to page through the results.
Conversion previews and rejected transfers create no history entries.

Read the latest transactions for an account or filter the history:

```powershell
java -jar target/finance-cli-0.4.0-cli.jar transaction list --account Cash
java -jar target/finance-cli-0.4.0-cli.jar transaction search --account Cash --category Transport --kind EXPENSE
```

Both commands accept inclusive `--from` and `--to` dates, `--kind`, `--category`, `--limit`, and `--offset`.
Use `--kind INCOME` or `--kind EXPENSE` to disambiguate category names shared by both types.
Rows are tab-separated and contain the ID, financial date, entry kind, amount and currency, category ID, and description.
Use `--min-amount` and `--max-amount` for inclusive bounds on the recorded amount in the account currency.
Sort the filtered history before pagination with `--sort DATE_DESC` (default), `DATE_ASC`, `AMOUNT_DESC`, or `AMOUNT_ASC`.
Amount ties use the newest date and audit timestamp first. Identifier and entry kind complete the ordering.

See the [terminal demonstrations](docs/demonstrations.md) for repeatable scenarios with synthetic data.

## Portfolio demonstration

These screenshots show FinanceCLI v0.4.0 running with synthetic data in a
disposable PostgreSQL database. The [terminal demonstrations](docs/demonstrations.md)
describe how to reproduce the workflows.

[Download the FinanceCLI portfolio ZIP](https://github.com/Bambino48/finance-cli/releases/download/v0.4.0/FinanceCLI-v0.4.0-Portfolio.zip) with the French and English PDFs, three screenshots, and useful links.

### Import and match a statement

The CLI matches both imported rows, rejects a duplicate import, and preserves the
balance of 15,000 XOF.

![Terminal output showing two matched rows, duplicate rejection, and the 15,000 XOF balance](docs/portfolio/01-statement-import.png)

### Transfer EUR to XOF

The transfer records the fictional exchange rate and uses half-even rounding.

![Terminal output showing the EUR-to-XOF transfer, exchange rate, rounding mode, and updated balances](docs/portfolio/02-cross-currency-transfer.png)

### Reverse the transfer and reconcile

A compensating entry restores both balances. Journal reconciliation reports zero discrepancies.

![Terminal output showing the reversal, restored balances, and zero reconciliation discrepancies](docs/portfolio/03-reversal-and-reconciliation.png)

## Product goals

- Keep financial data local and under the user's control.
- Represent money exactly and preserve financial invariants.
- Offer a clear, scriptable and cross-platform CLI.
- Provide auditable persistence, backup and restore workflows.
- Maintain a professional, reproducible and security-conscious build.

## Currencies

Set `FINANCECLI_DEFAULT_CURRENCY` to choose the default for new accounts, budgets and savings
goals. An explicit `--currency` overrides it. The fallback is XOF.

```powershell
java -jar target/finance-cli-0.4.0-cli.jar currency list
java -jar target/finance-cli-0.4.0-cli.jar currency convert --amount 100 --from USD --to XOF --rate 600.25 --rounding HALF_EVEN
```

The catalog lists ISO codes with a defined monetary precision. Conversion is a preview using
your quoted target units per source unit. It rounds once at target precision using the required
rounding mode. XOF uses zero decimal places. Existing money operations retain currency checks.

## Monthly budgets

```powershell
java -jar target/finance-cli-0.4.0-cli.jar budget create --category Transport --amount 50000 --period monthly --month 2026-01
java -jar target/finance-cli-0.4.0-cli.jar budget list
java -jar target/finance-cli-0.4.0-cli.jar budget status
```

Create the expense category first and apply PostgreSQL migration `V002` using the distribution guide.
Budgets use the configured default currency and current UTC month. Use `--currency` and `--month` for an explicit
currency and month. A category, currency and month can have one budget. Both list and status accept
`--limit` and `--offset`. Status counts posted expenses on all accounts in the budget's currency
and month. It shows an overspending amount only when spending exceeds the limit.

## Savings goals

```powershell
java -jar target/finance-cli-0.4.0-cli.jar savings create --name Laptop --target 350000 --currency XOF
java -jar target/finance-cli-0.4.0-cli.jar savings contribute --goal <goal-id> --amount 25000
java -jar target/finance-cli-0.4.0-cli.jar savings contributions --goal <goal-id>
java -jar target/finance-cli-0.4.0-cli.jar savings status
```

Apply PostgreSQL migration `V003` first. Use the UUID returned by `savings create` when recording
or listing contributions. Contributions inherit the goal currency, optionally accept `--date`,
and track progress independently of account balances. Each successful contribution command records
a new entry. The status shows collected and remaining amounts, the percentage and whether the goal
was reached. Both history and status accept `--offset` and `--limit`.

## Recurring transactions

```powershell
java -jar target/finance-cli-0.4.0-cli.jar recurring create --account Cash --category Salary --kind INCOME --amount 1000 --start 2026-01-31 --frequency MONTHLY
java -jar target/finance-cli-0.4.0-cli.jar recurring list
java -jar target/finance-cli-0.4.0-cli.jar recurring run --rule <rule-id> --through 2026-03-31
```

Apply PostgreSQL migration `V004` first. Rules inherit the account currency, use a category matching
their kind, and support `WEEKLY`, `MONTHLY` and `YEARLY` frequencies. Creating a rule only stores
its definition. Run it explicitly to post occurrences through the given date, inclusive. Each run
processes at most `--limit` occurrences (50 by default, up to 200). Pass the reported next index
as `--from-index` for later batches. Replaying a batch skips occurrences already posted. If posting
stops partway, earlier committed occurrences survive and can be safely replayed.

## Financial dashboard

Use `java -jar target/finance-cli-0.4.0-cli.jar dashboard` for a snapshot of account counts and total balances by currency. It includes all accounts and keeps currencies separate.

## Cash flow

```powershell
java -jar target/finance-cli-0.4.0-cli.jar cash-flow --from 2026-01-01 --to 2026-01-31
```

The report groups posted income, expenses and net flow by currency. Both financial dates are inclusive.
Opening balances and internal transfers are excluded.

## Monthly financial report

```powershell
java -jar target/finance-cli-0.4.0-cli.jar report monthly --month 2026-01
```

The report covers the full calendar month, including the first and last day. It shows posted income,
expenses and net flow separately for each currency, with the same exclusions as the cash flow report.

## Annual financial report

```powershell
java -jar target/finance-cli-0.4.0-cli.jar report annual --year 2026
```

The report aggregates posted income, expenses and net flow by currency from January 1 through
December 31, inclusive. Opening balances and internal transfers are excluded.

## Expenses by category

```powershell
java -jar target/finance-cli-0.4.0-cli.jar report expenses-by-category --from 2026-01-01 --to 2026-01-31
```

Both financial dates are inclusive. For each currency, the report lists categories with posted expenses
across accounts, ordered by highest expense total first. It excludes income and internal transfers.

## Compare financial periods

```powershell
java -jar target/finance-cli-0.4.0-cli.jar report compare --baseline-from 2026-01-01 --baseline-to 2026-01-31 --from 2026-02-01 --to 2026-02-28
```

The report shows posted income, expenses and net flow for each period, plus the comparison amount
minus the baseline amount. All dates are inclusive. Periods can differ in length or overlap. A
currency that occurs in only one period has zero totals in the other. Opening balances and
internal transfers are excluded.

## Cash flow forecast

```powershell
java -jar target/finance-cli-0.4.0-cli.jar report forecast --baseline-from 2026-01-01 --baseline-to 2026-01-31 --from 2026-02-01 --to 2026-02-28
```

The forecast uses posted income and expenses from the baseline only. It multiplies each baseline
total by the forecast day count and divides by the baseline day count. Dates are inclusive, and
the forecast must start after the baseline ends. The calculation assumes a constant daily rate.
Each projected total is rounded once to the currency's minor unit using half-even rounding. Net
flow is projected income minus projected expenses. Currencies remain separate. Opening balances,
internal transfers and unposted recurring transactions are excluded.

## CSV import

```powershell
java -jar target/finance-cli-0.4.0-cli.jar import --account Cash --file imports/transactions.csv
```

Use a regular UTF-8 file with the exact header and column order below. Quote fields containing
commas or quotes. The account and matching categories must already exist.

```csv
kind,category,amount,currency,date,description
INCOME,Salary,1000,XOF,2028-02-28,Salary
EXPENSE,Transport,250,XOF,2028-02-29,"Taxi, airport"
```

Each batch accepts up to 1,000 income and expense rows and 1 MiB per file. Dates use
`YYYY-MM-DD` and amounts are positive exact decimals in the account currency. Rows are applied
in file order. The entire batch rolls back on a validation or storage failure. The import
rejects exact duplicates within the file or in the account's active history. The comparison
uses the account, kind, category, financial date, exact amount, currency and description. Reversed
operations are excluded so that a replacement can be entered. A duplicate rejects the entire batch.

## Transaction matching

```powershell
java -jar target/finance-cli-0.4.0-cli.jar transaction match --account Cash --file imports/transactions.csv
```

Use the CSV import format to compare an external statement with active account history. The match
requires the same kind, category, financial date, exact amount, currency and description. The
command reports a transaction ID only for a unique match. Repeated input records with a possible
match and records with multiple candidates are marked ambiguous. The command returns 1 if any
record is unmatched or ambiguous. It performs a read-only comparison.

## Secure CSV export

Create an `exports` directory that you control and choose a new filename.

```powershell
java -jar target/finance-cli-0.4.0-cli.jar export --format csv --account Cash --output exports/cash.csv
```

The UTF-8 file uses RFC 4180 quoting and contains the selected account's transaction history,
including incoming and outgoing transfers. Use `--from` and `--to` to apply inclusive financial
dates. If more than 10,000 entries match, narrow the date range and retry. Possible spreadsheet
formula prefixes in descriptions are neutralized with an apostrophe, including prefixes after
leading spaces or combining marks. Control and Unicode line-separator characters become spaces.
When opening the CSV in a spreadsheet, import descriptions as text and take care when
saving and opening the file again. [OWASP CSV injection](https://owasp.org/www-community/attacks/CSV_Injection)
Terminal output replaces unsafe control, format and line-separator characters in displayed
financial text with question marks. JSON export preserves the original description.
Use an existing, unshared directory owned by the account running FinanceCLI. The filesystem
must support hard links and POSIX permissions or ACLs. On POSIX, directories writable by a
group or by other users are refused. On Windows, review the destination directory ACL before
exporting. FinanceCLI verifies private file permissions before writing and before publishing,
and refuses to replace existing files.

## JSON export

```powershell
java -jar target/finance-cli-0.4.0-cli.jar export --format json --account Cash --output exports/cash.json
```

The UTF-8 file contains an array of transaction objects with the same fields and filters as the CSV
export. Amounts are decimal strings to preserve precision and currency scale in downstream tools.
Transfer entries use `null` for `category_id`. Descriptions retain their original text, and an empty
history produces `[]`. JSON exports use the same private file protections and 10,000-entry limit.

## Exit codes


| Code | Meaning |
| --- | --- |
| `0` | Success, help, version, or an empty result page |
| `1` | Operation rejected, such as a missing account, duplicate name, insufficient funds, concurrent update, or unavailable command |
| `2` | Invalid syntax, options, values, or argument combinations |
| `3` | Configuration, database, or unexpected execution failure |

Diagnostics go to stderr. Diagnostic messages do not echo raw argument values or exception details.

## Planned technology baseline

- Java 25 LTS
- Maven with Maven Wrapper
- Picocli
- PostgreSQL through JDBC
- JUnit and property-based testing
- GitHub Actions

Dependencies will be introduced progressively and pinned only after compatibility, license and security review.

## Encrypted PostgreSQL backups

Use an existing, private destination directory on a filesystem supporting hard links and
private file permissions. Provide absolute paths to trusted executables and to an approved
GnuPG home containing the intended public recipient. Verify the full fingerprint separately
before exporting financial data.

```powershell
java -jar target/finance-cli-0.4.0-cli.jar backup --output backups/finance.dump.gpg --pg-dump '<absolute pg_dump path>' --gpg '<absolute gpg path>' --keyring '<absolute GnuPG home>' --recipient '<verified fingerprint>'
```

The command uses the usual FinanceCLI PostgreSQL environment, the IPv4 loopback address and
the `financecli` schema. Use `pg_dump` compatible with the database server. PostgreSQL cluster
roles and other schemas need their own backup. FinanceCLI streams the custom dump to GnuPG
without writing a plaintext dump. It publishes the encrypted file only after both tools
succeed and refuses to replace an existing file. Keep the backup recipient's recovery material
separate from the backup. See the [key management procedure](docs/security/key-management.md).

The backup contains confidential financial data. Encryption protects the stored archive.

Verify a backup locally with the recovery key and compatible `pg_restore`.

```powershell
java -jar target/finance-cli-0.4.0-cli.jar backup-verify --file backups/finance.dump.gpg --pg-restore '<absolute pg_restore path>' --gpg '<absolute gpg path>' --keyring '<absolute recovery GnuPG home>'
```

Verification requires GnuPG to confirm authenticated decryption and PostgreSQL to read the
custom archive. It streams the decrypted bytes directly to `pg_restore`, discards generated
SQL, and uses no database connection or plaintext file. The recovery key must be available to
GnuPG. The optional `--sha256` compares the encrypted bytes with a digest obtained from a
trusted record. The command verifies archive integrity and readability. Backup provenance
and a successful database restore require separate evidence.
[PostgreSQL pg_restore](https://www.postgresql.org/docs/18/app-pgrestore.html) ·
[GnuPG status protocol](https://github.com/gpg/gnupg/blob/master/doc/DETAILS)
[Tested PostgreSQL dump format](https://www.postgresql.org/docs/18/app-pgdump.html) ·
[GnuPG encryption commands](https://www.gnupg.org/documentation/manuals/gnupg/Operational-GPG-Commands.html)

Restore a trusted archive into a distinct empty recovery database with `restore` and a required
`--sha256` from the backup inventory. The command verifies a private encrypted copy before writing
to the target in one transaction. Follow the [incident recovery procedure](docs/security/incident-recovery.md)
for the command, reconciliation checks and cutover.

## Operational audit events

Set `FINANCECLI_AUDIT=true` in the CLI process environment to emit audit events to stderr.
Keep stdout available for normal command output.

```powershell
$env:FINANCECLI_AUDIT = 'true'
java -jar target/finance-cli-0.4.0-cli.jar journal verify
```

An event contains a UTC completion timestamp, the registered command name, the outcome and the exit
code. Parse failures use the action `cli.parse`. Help and version output do not generate completion
events. The audit includes successful and rejected commands and technical failures. It excludes
arguments, user-provided identifiers, amounts, descriptions, file paths, credentials and exception
details.

The audit stream describes CLI outcomes. The PostgreSQL accounting journal remains the source
for posted financial operations. Collect stderr with a trusted local collector if retention is
required. A captured stream can include regular CLI diagnostics alongside audit events, and should
be handled as operational data. Abrupt process termination can leave an invocation without an
event. No log file is created automatically.

## Architecture

FinanceCLI follows a pragmatic hexagonal architecture. The domain model must not depend on Picocli, JDBC, PostgreSQL, file formats or operating-system APIs.

See the [architecture overview](docs/architecture/README.md), [domain model](docs/architecture/domain-model.md), [relational model](docs/database/relational-model.md) and accepted decisions in [docs/adr](docs/adr/).

## Status

See [PROGRESS.md](docs/learning/PROGRESS.md) for verified progress, test results and remaining work.

## Build

The project targets Java 25 LTS. From PowerShell, run:

```powershell
.\mvnw.cmd verify
```

The current JAR contains the in-memory financial domain engine but is not yet an executable CLI.

## Security and privacy

Never commit real financial information, database dumps, exports, backups, credentials or cryptographic keys. Use synthetic data only. Please read [SECURITY.md](SECURITY.md) before reporting a vulnerability.

## Contributing

Development conventions and the local workflow are documented in [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE).
