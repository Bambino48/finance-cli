# FinanceCLI 0.4.0 — Draft release notes

Approved version for the final portfolio milestone. FinanceCLI is a Java 25
command-line application for personal finance on local PostgreSQL.

## Highlights

- Portable ZIP and Unix tarball with platform launchers, installation
  instructions and two verified demonstrations using synthetic data.
- Faster journal reconciliation with exact account balances and support for
  compensating operations.
- Centralized CLI configuration and application-layer CSV import.
- Deterministic property tests, PIT mutation reports, CycloneDX SBOM and
  report validation through FINANCE-QG-001.

## Install or upgrade

Verify the archive SHA-256, extract the package, and use Java 25. See the
[distribution guide](milestone-06-distribution.md) for PostgreSQL setup.
Back up your database before upgrading. Run `init` to validate the Flyway
history and `journal reconcile` to compare stored balances with the ledger.

## Release assets

Attach the Windows ZIP, Unix tarball, CycloneDX JSON and XML, and their
matching SHA-256 manifest from the verified release revision.
