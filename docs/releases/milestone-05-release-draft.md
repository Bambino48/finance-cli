# FinanceCLI 0.3.0 — Milestone 5 draft release notes

FinanceCLI is a Java 25 command-line application for personal finance on PostgreSQL.
This milestone strengthens local file handling, audit logging and incident recovery.

## Highlights

- Create GnuPG-encrypted PostgreSQL backups, verify archive integrity and restore
  into a separate empty recovery database with a trusted SHA-256.
- Emit optional audit events to standard error with sensitive arguments excluded.
- Apply private permissions to financial outputs and neutralize CSV formula prefixes
  and terminal control characters.
- Verify concurrency, corruption detection and the pgJDBC licenses in the distribution.

## Upgrade

Verify the ZIP against the SHA-256 published through the release channel. Extract
the archive, read the included guide and run `java -jar finance-cli.jar init`
to validate the database migration history. This milestone uses the existing
V001–V007 migrations. Keep a backup and verify the journal after upgrading.

## Publication preparation

- Version 0.3.0 is approved. Publication requires separate authorization.
- Verify that the release revision matches the checked distribution and attach
  the versioned ZIP and its matching SHA-256 with these release notes.
