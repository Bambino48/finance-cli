# FinanceCLI agent instructions

## Scope

Work only inside the FinanceCLI repository unless the user explicitly authorizes another location. Never modify sibling projects, including DevLogAnalyzer.

## Current baseline

- Language: English for code and public documentation; French for pedagogical explanations.
- Target runtime: Java 25 LTS.
- Build: Maven Wrapper, to be introduced in the technical initialization phase.
- Architecture: pragmatic hexagonal architecture with dependencies pointing toward the domain.
- Default currency: configurable, initially XOF.
- License: Apache License 2.0.

Do not introduce a dependency before checking its necessity, compatibility, maintenance status, license and known security concerns.

## Architecture rules

- `domain` contains business concepts, invariants and domain services.
- `application` contains use cases and input/output ports.
- `adapter.in` contains driving adapters such as Picocli.
- `adapter.out` contains persistence, file and reporting adapters.
- `bootstrap` performs composition and startup.
- Domain code must not import Picocli, JDBC, SQLite or serialization APIs.
- Prefer simple designs over speculative abstractions.

## Financial invariants

- Never represent money with `float` or `double`.
- Never construct `BigDecimal` from a binary floating-point value.
- Every amount has an explicit currency.
- Currency conversion is always explicit.
- Currency fraction digits and rounding policies are validated centrally.
- XOF must not be treated as a two-decimal currency.
- Invalid operations must not change persisted state.
- Internal transfers are atomic and do not count as external income or expense.
- Overdraft is forbidden by default until a documented policy allows it.
- Correct posted accounting operations with compensating entries when the accounting model requires it.

## Security rules

- Use synthetic financial data only.
- Never commit databases, backups, exports, reports, logs, credentials or keys.
- Use parameterized SQL and explicit transactions.
- Validate paths and resource limits at trust boundaries.
- Neutralize spreadsheet formulas and terminal control characters in generated output.
- Do not implement custom cryptography.
- Treat SQLite files as unencrypted unless encryption is deliberately implemented and documented.
- Avoid logging confidential financial values.

## Naming and style

- Java packages use lowercase names under `io.github.bambino48.financecli`.
- Types use `UpperCamelCase`; methods and variables use `lowerCamelCase`; constants use `UPPER_SNAKE_CASE`.
- Prefer immutable domain objects and explicit validation.
- Use UTC instants for audit events and domain-appropriate local dates for financial dates.

## Build and validation

Use the Maven Wrapper from the repository root:

- Windows verification: `.\mvnw.cmd verify`
- Linux/macOS verification: `./mvnw verify`
- Formatting repair: `.\mvnw.cmd spotless:apply`
- Dependency tree: `.\mvnw.cmd dependency:tree`

Do not use a globally installed Maven for canonical validation once the wrapper is available.

The proposed `FINANCE-QG-001` quality gate targets at least 95% instruction and line coverage and 90% branch coverage, with zero failed tests, compilation errors, blocking format violations, untreated critical findings or untreated detected secrets. Formatting and Checkstyle are enforced by `verify`. Coverage reporting is active; coverage thresholds become blocking with the first production domain code. Enable other checks progressively, but make each enabled mandatory report fail closed.

Never disable a test or quality rule merely to obtain a successful build. Report only commands and results actually observed.

## Git workflow

- Use GitHub Flow with short-lived branches such as `feat/*`, `fix/*`, `docs/*`, `test/*`, `security/*`, `chore/*` and `ci/*`.
- Use Conventional Commits.
- Before a commit, inspect status, diff and staged files; run applicable checks; scan for secrets and confidential data.
- Never force-push or rewrite shared history.
- Do not create a remote repository, push, change visibility, merge a pull request, publish a package or create a release without user authorization.

## Documentation

Update documentation with the code it describes. Keep `docs/learning/PROGRESS.md` factual and current after every coherent work lot. Record architecture decisions as ADRs and security assumptions in `docs/security/`.

## Resume procedure

At the beginning of a development session:

1. Read this file and `docs/learning/PROGRESS.md`.
2. Inspect `git status`, the current branch and recent history.
3. Confirm the current phase and next activity.
4. Reuse valid recent test evidence, but rerun checks affected by new changes.
5. Stop for authorization at published milestone, remote-operation and major architectural boundaries.

## Definition of Done

A feature is done only when requirements and financial invariants are satisfied, code compiles, relevant tests and enabled quality checks pass, risks are addressed or documented, errors are handled, documentation is current, Git changes are reviewed and no confidential data or secrets are introduced.
