# FinanceCLI terminal demonstrations

All names, transaction descriptions and exchange quotes in these examples are
fictional. The demonstrations use a fresh PostgreSQL database on loopback and
the packaged FinanceCLI JAR.

## Run the verified demonstration

Follow the [installation guide](releases/milestone-05-distribution.md) to
provision an empty test database with a dedicated login. Name the database
`financecli_demo_<suffix>`. Set `FINANCECLI_DEMO_DB_NAME`,
`FINANCECLI_DEMO_DB_USER`, `FINANCECLI_DEMO_DB_PASSWORD` and
`FINANCECLI_DEMO_DB_PORT` in the current shell. Use a fixture password.

Run the Maven Wrapper command below from the repository root.

```powershell
.\mvnw.cmd "-Pquality,integration" "-Dit.test=FinanceCliDemonstration" verify
```

On Linux or macOS use `./mvnw` with the same arguments. The scenario rejects
a database with an existing FinanceCLI schema before initialization. Recreate
a disposable database to repeat the run. The fixture is
[src/test/resources/demo/synthetic-statement.csv](../src/test/resources/demo/synthetic-statement.csv).
The scenario writes its JSON export to a temporary directory.

## Scenario 1 — Import and reconcile a statement

The demonstration creates `Demo Cash` in XOF, an income category
`Demo Stipend` and an expense category `Demo Travel`. It imports an income
of 20,000 XOF and an expense of 5,000 XOF.

```text
finance-cli import --account "Demo Cash" --file synthetic-statement.csv
finance-cli transaction match --account "Demo Cash" --file synthetic-statement.csv
finance-cli account balance --name "Demo Cash"
```

The import reports two rows. Matching finds both rows, and the balance is
15,000 XOF. A second import of the same CSV returns exit code 1 and retains
that balance. The JSON export contains both synthetic descriptions.

## Scenario 2 — Transfer between currencies and reverse it

The demonstration opens `Demo Euro` with 25.00 EUR of synthetic income. It
transfers 10.00 EUR to `Demo Cash` at a fictional quote of 650.125 XOF per EUR
using half-even rounding.

```text
finance-cli transfer --from "Demo Euro" --to "Demo Cash" --amount 10.00 --currency EUR --rate 650.125 --rounding HALF_EVEN --date 2026-01-13
finance-cli currency history --from EUR --to XOF
finance-cli journal reverse --origin TRANSFER --id <transfer-id> --reason "Synthetic correction"
finance-cli journal reconcile
```

Copy the transfer ID printed by the transfer command when replaying the
reversal manually. After the transfer the balances are 15.00 EUR and
21,501 XOF. The reversal restores 25.00 EUR and 15,000 XOF. Reconciliation
reports two accounts checked and zero discrepancies.

In the terminal snippets, run `.\finance-cli.cmd` on Windows or
`./finance-cli` on Linux and macOS from your extracted distribution.
