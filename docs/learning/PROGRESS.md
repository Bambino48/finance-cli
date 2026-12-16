# FinanceCLI progress journal

## Current state

| Field | Value |
|---|---|
| Current version | Version 1 — Foundations and financial engine |
| Current phase | Phase B — Design |
| Current activity | Activities 11–17 — Requirements, domain, architecture, security and testing |
| Current branch | `docs/phase-b-design` |
| Validated activities | Activities 01–07; Phase B continuation authorized |
| Completed activities | 01–07 and 11–17 after the Phase B commit is created |
| Global reference progress | 14/120 after the Phase B commit is created |
| Available features | None; documentation and governance only |

## Completed work

- Audited the Windows, PowerShell, Java, Maven, Git and GitHub CLI environment.
- Confirmed the masterclass directory is not a Git repository and `finance-cli` did not exist.
- Confirmed the user owns the masterclass directory with full control.
- Initialized an independent local Git repository on `main`.
- Added repository conventions, governance, initial requirements, architecture, security and testing documentation.
- Specified Version 1 account, category, income, expense, transfer and transaction-query behaviors with stable requirement identifiers.
- Defined technical constraints for time, identifiers, money, persistence, CLI boundaries and resource limits.
- Documented the initial domain model, transfer sequence and requirements-to-test traceability.
- Accepted ADRs for monetary representation, typed UUIDs/injected time and atomic transfers.
- Added an explicit security risk register without claiming unimplemented controls.

## Validated decisions

- Java 25 LTS target.
- Apache License 2.0.
- Configurable default currency, initially XOF.
- `BigDecimal`-based monetary representation with explicit currency validation.
- Overdraft forbidden by default.
- Base package `io.github.bambino48.financecli`.
- Pragmatic hexagonal architecture.
- Canonical monetary scale follows the currency fraction digits with `RoundingMode.UNNECESSARY`.
- Same-currency transfers are atomic application use cases spanning two account states.
- Domain identifiers are typed UUID wrappers; current time is provided through an injected `Clock`.
- `FINANCE-QG-001` adopted as a progressively enabled target.
- GitHub repository intended to become public only after an explicit publication review.

## Environment findings

- PowerShell 7.7.0, Git 2.56.1 and Maven 3.10.0 are available.
- Maven currently runs with OpenJDK 26.0.2.1, which is not the selected LTS target.
- Direct `java` resolution uses an obsolete Oracle Java 8 shim while `javac` resolves to JDK 26.
- Temurin JDK 17.0.16 is also installed.
- GitHub CLI 2.106.1 is installed, but authentication is not currently usable; the audit also observed DNS failure reaching GitHub.
- The C: drive had 33.1 GB free during the audit.

## Tests and quality evidence

- No application build or tests exist yet because Phase B contains documentation only.
- Requirements are mapped to planned unit, property, contract and integration evidence.
- `FINANCE-QG-001` is documented but not yet automated.

## Security status

- No real financial data has been introduced.
- Local databases, backups, exports, reports, secrets and keys are excluded by `.gitignore`.
- Initial trust boundaries and threats are documented.
- Ten initial security risks are tracked; no unimplemented control is marked complete.
- Encryption at rest remains undecided and is not claimed.

## Known risks and remaining work

- Install or select a Java 25 LTS distribution and align Java command resolution after explicit approval.
- Re-authenticate GitHub CLI and verify network access before remote repository work.
- Audit and select exact dependency versions during technical initialization.
- Validate Phase B decisions before implementing the financial domain.
- Define SQLite concurrency controls before persistence implementation.
- No GitHub Issues, milestones, pull requests or remote repository exist yet.

## Important commits

- `chore: initialize finance-cli repository` — foundation commit represented by this journal state.
- `docs: define finance domain and architecture` — Phase B design commit represented by this journal state.

## Next activity

Pause at the Phase B architecture milestone. After validation, continue with Phase C: Maven Wrapper, dependency audit, initial source layout, JUnit/JaCoCo and local quality automation.
