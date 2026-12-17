# Technical specification

## Runtime and build

- Target Java 25 LTS without preview features.
- Build with a pinned Maven Wrapper version.
- Produce a deterministic executable JAR before considering native packaging.
- Use UTF-8 for source files, resources and generated text.
- Support Windows, Linux and macOS terminals.

Exact plugin and dependency versions are selected during Phase C after compatibility, license and vulnerability review.

## Code organization

- Base package: `io.github.bambino48.financecli`.
- Domain code uses only the Java standard library.
- Application services depend on input and output ports.
- Adapters depend inward and translate technical failures into application-level failures.
- `bootstrap` is the composition root; domain objects do not locate dependencies globally.

## Determinism and time

- Inject `java.time.Clock` where current time is required.
- Store audit timestamps as `Instant` in UTC.
- Represent user financial dates as `LocalDate`.
- Generate identifiers through an application port so tests can be deterministic.
- Apply explicit stable ordering before presenting collections.

## Monetary representation

- Use `BigDecimal` created from decimal strings or exact integer values.
- Associate every value with `java.util.Currency`.
- Canonicalize scale to the currency's ISO fraction digits using `RoundingMode.UNNECESSARY` for entered and stored amounts.
- XOF therefore has scale 0; values such as `1.50 XOF` are invalid rather than silently rounded.
- Arithmetic between different currencies is rejected.
- Operations that mathematically require rounding must receive an explicit rounding policy at the use-case boundary.
- Persist canonical decimal text or exact minor units only after a database ADR; never persist a binary floating-point representation.

## Persistence requirements for Version 2

- PostgreSQL access uses JDBC prepared statements through the pinned pgJDBC driver.
- Connections authenticate with a least-privilege database role. Non-loopback production-like connections require verified TLS.
- Multi-record financial operations use explicit transactions and rollback on any failure.
- Migrations are ordered, immutable after publication and verified on startup.
- Connection and statement acquisition use bounded timeouts. Transaction failures never reuse an uncertain connection.
- Concurrent financial updates lock affected account rows in canonical identifier order and retain optimistic version predicates.
- Repository methods do not commit independently inside a larger unit of work.

## CLI requirements for Version 2

- Picocli is isolated in the driving adapter.
- Human-readable output and machine-readable JSON are explicit modes.
- Color can be disabled and is disabled automatically when inappropriate.
- Standard output carries requested results; standard error carries diagnostics.
- Sensitive values are not echoed in errors or logs.
- Exit codes remain stable and documented.

## Observability

- Use structured, minimal logs with no account balances, transaction descriptions or imported rows by default.
- Correlation identifiers may be logged, but identifiers must not be presented as authentication secrets.
- Stack traces are available only in an explicit diagnostic mode.

## Resource limits

Import size, export range, description length, query page size and backup size require explicit configurable bounds before their features ship. No unbounded file read or unbounded result materialization is permitted.

## Compatibility and evolution

- Public CLI behavior follows Semantic Versioning once released.
- Database migrations must be forward-safe and backed up before destructive transformations.
- Introduction of double-entry accounting requires a lossless, tested migration plan from the earlier transaction model.
