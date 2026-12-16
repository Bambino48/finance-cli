# Contributing to FinanceCLI

## Development workflow

1. Start from an up-to-date `main` branch.
2. Create a focused GitHub Flow branch.
3. Implement one coherent change with tests and documentation.
4. Run all applicable local checks.
5. Inspect the diff and staged files for secrets or private financial data.
6. Commit using Conventional Commits.
7. Open a pull request only when remote operations are authorized.

## Commit examples

```text
feat: implement immutable money value object
test: verify monetary rounding invariants
security: harden financial data exports
docs: document account domain rules
```

## Data policy

Only fictional, synthetic data may be used in source code, tests, samples, screenshots and reports. Never copy a real bank statement or real personal finance record into the repository.

## Quality expectations

- Preserve financial precision and invariants.
- Add behavioral tests for every change.
- Keep domain code independent from external frameworks.
- Treat compiler, test, formatting, static-analysis and security failures as defects.
- Update `docs/learning/PROGRESS.md` with observed results.

## Local validation

From PowerShell:

```powershell
.\mvnw.cmd verify
```

This compiles with the Java 25 API target, runs tests, generates the JaCoCo report, verifies formatting and executes Checkstyle. Use `.\mvnw.cmd spotless:apply` only to apply deterministic formatting, then review its diff.
