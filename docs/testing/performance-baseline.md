# Activity 110 — CLI performance benchmark

The benchmark measures elapsed wall-clock time for the packaged CLI and a local
PostgreSQL database. Every invocation runs a new JVM, so startup, local database
access, result rendering and test-harness output capture are included. An
independent `--version` workload measures a no-database baseline. The results
are end-to-end measurements. Use JMH for a future Java microbenchmark if an
isolated JVM hotspot warrants one.

## Reproduce

1. Start an isolated local PostgreSQL service. Create a fresh empty database
   named `financecli_perf_<suffix>` owned by a dedicated login without
   superuser, database-creation or role-creation privileges. Use a fixture
   password and bind PostgreSQL to loopback.
2. Set `FINANCECLI_PERF_DB_NAME`, `FINANCECLI_PERF_DB_USER`,
   `FINANCECLI_PERF_DB_PASSWORD` and `FINANCECLI_PERF_DB_PORT` in the test
   process environment. The benchmark checks the name, role and database
   emptiness before applying any migration.
3. Run `mvnw.cmd "-Pintegration" "-Dit.test=CliPerformanceBenchmark" verify`
   on Windows or `./mvnw -Pintegration -Dit.test=CliPerformanceBenchmark verify`
   on Linux or macOS. The explicit selector keeps the benchmark out of the
   regular integration suite. The test saves raw samples to
   `target/performance-samples.csv` after the run succeeds.
4. Stop the disposable PostgreSQL instance after the run. Use a fresh empty
   database for another run.

## Workload

The executable initializes the schema. The fixture inserts synthetic transactions
in two stages, at 10,000 and 100,000 rows. Both contain a single XOF account,
two categories, equal numbers of incomes and expenses, and dates spread over
2025. The fixture synchronizes the materialized balance and runs PostgreSQL
`ANALYZE` before timing. Setup and fixture loading are outside the measurement.

- Filtered search takes the first 50 expense rows for one account and category.
- Cash flow aggregates the full year and checks exact income, expense and net amounts.
- Journal reconciliation covers the full history and checks that there is no discrepancy.

Each workload has one uncounted warm-up and five recorded samples. Results are
validated on every invocation. Report the median and observed range. This small
fixed-order local run is a baseline for activity 111. It does not isolate SQL
execution time or establish a latency target for other machines.

## Baseline measured locally

Windows, Intel Core i5-8365U (8 logical processors), Temurin Java 25.0.5.1
and PostgreSQL 18.7 on loopback. All 35 timed invocations passed the assertions.
Times are rounded to whole milliseconds.

| Workload | History rows | Median (ms) | Min–max (ms) |
| --- | ---: | ---: | ---: |
| `--version` | 0 | 587 | 565–693 |
| Filtered search | 10,000 | 1,375 | 1,270–1,418 |
| Cash flow | 10,000 | 1,084 | 1,013–1,239 |
| Journal reconciliation | 10,000 | 1,372 | 1,320–1,658 |
| Filtered search | 100,000 | 1,703 | 1,508–2,131 |
| Cash flow | 100,000 | 1,464 | 1,355–1,503 |
| Journal reconciliation | 100,000 | 2,499 | 2,376–2,625 |

Reconciliation had the largest median increase at the higher volume,
1,127 ms in this run. It is the first candidate for query plan measurement
in activity 111. The end-to-end timings alone do not identify a SQL bottleneck.

## Activity 111 — Reconciliation SQL

The reconciliation query now aggregates only asset movements. Reversed external
postings are excluded by the existing effective view. Reversed transfers are
excluded with an anti-join on their original ID. Source debits and destination
credits use their respective stored minor units, including cross-currency credits.
The sum remains exact and the query reads balances and movements in one statement.
The named-account query resolves the normalized account name before collecting
movements. Zero-movement accounts are retained by the final left join.

The A/B comparison uses the pre-change and rebuilt JARs on the same PostgreSQL
18.7 fixture. The fixture has 100,000 transactions on one XOF account and 100
transactions on a second XOF account. Both account balances are materialized.
There are no transfers or reversals in this performance fixture. The PostgreSQL
functional suite separately checks transfer and reversal behavior.

Five samples per variant and scope alternate execution order. PostgreSQL measures
server execution using `EXPLAIN (ANALYZE, BUFFERS, TIMING OFF, FORMAT JSON)`.
The CLI measurement includes process startup, storage access, rendering and
output capture. The A/B script verifies identical query rows and CLI output for
each scope. Local plans, samples and the comparison script are in
`target/activity-111/`.

| Scope | SQL before (ms) | SQL after (ms) | CLI before (ms) | CLI after (ms) |
| --- | ---: | ---: | ---: | ---: |
| All accounts | 1,127.1 | 340.9 | 2,956.8 | 2,473.4 |
| Named account with 100 movements | 742.8 | 22.8 | 2,144.1 | 1,484.4 |

The values are medians. Both legacy scopes materialized the originals CTE and
ran the lateral posting projection 100,100 times. All five legacy plans per scope
wrote 1,709 temporary blocks. All optimized plans recorded zero temporary blocks.
The named-account plan still chose a sequential scan on this two-account fixture.
Its improvement came with earlier filtering and removal of the journal
materialization. The all-account CLI result varied substantially, including a
slower optimized outlier. The medians describe this run and should not be treated
as a latency guarantee. Other query families and transfer-heavy workloads were
outside this comparison.
