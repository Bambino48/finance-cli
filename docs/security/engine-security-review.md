# In-memory financial engine security review

- Review date: 2026-12-16
- Scope: Version 1 in-memory domain engine through activity 34
- Branch reviewed: `docs/engine-milestone-audit`

## Outcome

No critical or high-severity defect remains known in the reviewed in-memory scope. This is not a persistence, CLI or release security approval.

## Controls verified

- Production domain code imports only Java standard-library and internal domain types.
- No `float` or `double` monetary representation is present.
- No disabled or skipped tests are configured.
- No debug printing, stack-trace printing, TODO or FIXME marker is present in source code.
- Names and descriptions reject ISO control characters.
- Invalid operations preserve original immutable states.
- Same-currency transfers preserve total assets.
- Diagnostic representations do not expose balances, monetary values, account/category names or descriptions.
- Secret-pattern and confidential-file scans found no committed secret or operational financial data.

## Finding remediated during review

### SEC-011 — Implicit record text could expose financial values

- Initial severity: Medium
- Status: Remediated and regression-tested
- Description: generated record `toString()` output for `Account` and `Money`, plus direct name and description text, could be logged accidentally.
- Treatment: explicit minimal or redacted `toString()` implementations and removal of the invalid amount from precision-error messages.

## Residual risks and untested boundaries

- Atomicity is mathematical and in-memory only; SQLite ACID persistence is not implemented or tested.
- Name uniqueness is prepared through normalized keys but is not yet enforced by a repository or use case.
- No CLI boundary, exit code, JSON output or terminal rendering exists yet.
- No dependency vulnerability scanner or SBOM is active.
- GitHub CI has not executed because no remote repository exists.
- Global Java command resolution remains mixed; canonical builds must explicitly select the intended JDK.
- SQLite permissions, database corruption, backup, restore and concurrency are outside this milestone.

## Decision

The in-memory domain engine is suitable to proceed to relational-model design after milestone validation. It is not yet suitable for managing real financial data.

## Post-review validation

On 2026-12-17, Eclipse Temurin OpenJDK 25.0.5.1+2 LTS completed the full `clean verify` quality gate. The earlier actual-runtime evidence gap is closed; GitHub CI and release-candidate validation remain separate publication requirements.
