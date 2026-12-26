# Security Policy

## Supported versions

FinanceCLI 0.4.0 is the supported release baseline. Security fixes are developed on the active development branch.

## Reporting a vulnerability

Do not disclose a suspected vulnerability in a public issue. Use GitHub private vulnerability reporting if enabled for the repository, or contact the repository owner privately.

Include the affected component, reproduction conditions, expected impact and a minimal synthetic proof of concept. Do not include real financial data, credentials or secrets.

## Security principles

- Financial data is confidential by default.
- The application operates locally without a mandatory cloud service.
- PostgreSQL storage and backup encryption are operational controls.
- SQL statements must be parameterized.
- Multi-step financial changes must be atomic.
- Imports and exports are untrusted boundaries.
- Logs must avoid confidential financial information.
- Dependencies and build artifacts must be auditable.

See the [threat model](docs/security/threat-model.md) for current assumptions and unresolved risks.
