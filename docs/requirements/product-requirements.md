# Product requirements

## Vision

FinanceCLI is an offline-first personal finance command-line application. It gives users control over their financial records without requiring a cloud service.

## Initial users

Individuals, students, developers, freelancers and sole proprietors who prefer local command-line tools and value privacy.

## Version 1 scope

Version 1 establishes the financial core without persistent storage. It will support exact monetary values, accounts, categories, income, expenses and atomic same-currency transfers through application use cases.

## Core requirements

- Monetary calculations are exact and currency-aware.
- XOF is the configurable initial default currency.
- Overdraft is forbidden by default.
- Rejected operations do not modify state.
- Internal transfers do not alter total assets or count as external cash flow.
- Domain behavior remains independent of CLI and persistence frameworks.
- All examples and automated tests use synthetic data.

## Out of scope for Version 1

- SQLite persistence and production CLI commands.
- Budgets, savings goals and recurring transactions.
- Multi-currency conversion.
- Double-entry accounting.
- Encryption at rest.
- Cloud synchronization, REST APIs and graphical clients.

## Non-functional requirements

- Windows, Linux and macOS compatibility.
- Reproducible builds through Maven Wrapper.
- Clear exit codes and automation-friendly output when the CLI is introduced.
- No mandatory Internet connection at runtime.
- No confidential financial data in logs, examples or repository history.

Detailed behavior and acceptance criteria are defined in the [functional specification](functional-specification.md). Technical constraints are defined in the [technical specification](technical-specification.md).
