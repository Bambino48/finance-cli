# FinanceCLI progress journal

## Current state

| Field | Value |
|---|---|
| Current version | Version 1 — Foundations and financial engine |
| Current phase | Phase A — Professional initialization |
| Current activity | Activities 02–07 — Local repository foundations |
| Current branch | `main` |
| Validated activities | Activity 01; local Phase A continuation authorized |
| Completed activities | 01–07 after the foundation commit is created |
| Global reference progress | 7/120 after the foundation commit is created |
| Available features | None; documentation and governance only |

## Completed work

- Audited the Windows, PowerShell, Java, Maven, Git and GitHub CLI environment.
- Confirmed the masterclass directory is not a Git repository and `finance-cli` did not exist.
- Confirmed the user owns the masterclass directory with full control.
- Initialized an independent local Git repository on `main`.
- Added repository conventions, governance, initial requirements, architecture, security and testing documentation.

## Validated decisions

- Java 25 LTS target.
- Apache License 2.0.
- Configurable default currency, initially XOF.
- `BigDecimal`-based monetary representation with explicit currency validation.
- Overdraft forbidden by default.
- Base package `io.github.bambino48.financecli`.
- Pragmatic hexagonal architecture.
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

- No application build or tests exist yet.
- Repository validation and secret-pattern inspection are required before the first commit.
- `FINANCE-QG-001` is documented but not yet automated.

## Security status

- No real financial data has been introduced.
- Local databases, backups, exports, reports, secrets and keys are excluded by `.gitignore`.
- Initial trust boundaries and threats are documented.
- Encryption at rest remains undecided and is not claimed.

## Known risks and remaining work

- Install or select a Java 25 LTS distribution and align Java command resolution after explicit approval.
- Re-authenticate GitHub CLI and verify network access before remote repository work.
- Audit and select exact dependency versions during technical initialization.
- Refine functional and technical requirements before implementing the financial domain.
- No GitHub Issues, milestones, pull requests or remote repository exist yet.

## Important commits

- `chore: initialize finance-cli repository` — foundation commit represented by this journal state.

## Next activity

Pause at the Phase A foundation milestone. After validation, continue with Phase B: detailed requirements, domain modeling, architecture decisions, threat-model refinement and test strategy.
