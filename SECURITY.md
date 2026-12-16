# Security Policy

## Supported versions

FinanceCLI has not published a release yet. Security fixes currently target the development branch.

## Reporting a vulnerability

Do not disclose a suspected vulnerability in a public issue. Use GitHub private vulnerability reporting once the remote repository is available. Until then, report it privately to the repository owner.

Include the affected component, reproduction conditions, expected impact and a minimal synthetic proof of concept. Do not include real financial data, credentials or secrets.

## Security principles

- Financial data is confidential by default.
- The application operates locally without a mandatory cloud service.
- SQLite is not assumed to provide encryption at rest.
- SQL statements must be parameterized.
- Multi-step financial changes must be atomic.
- Imports and exports are untrusted boundaries.
- Logs must avoid confidential financial information.
- Dependencies and build artifacts must be auditable.

See the [initial threat model](docs/security/threat-model.md) for current assumptions and unresolved risks.
