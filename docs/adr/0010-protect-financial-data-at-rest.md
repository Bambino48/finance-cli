# ADR 0010 — Protect financial data at rest

Status: Proposed for deployment. Portable key custody was tested in activity 95.

## Context and scope

FinanceCLI uses PostgreSQL for transactions, balances, journal and exchange history. The
server and operating system control the live storage. The CLI creates CSV and JSON exports
and reads operator-supplied CSV files. Its private export permissions are access controls.
Any future backup must account for each copy and its destination.

Protect PostgreSQL data files, WAL, tablespaces, server temporary storage, snapshots and
offline backup copies. Include client export and import directories, temporary files, and the
host storage containing any VM or WSL virtual disks. Server data paths may span several
volumes. Review relevant swap, hibernation and crash-dump locations in the deployment inventory.

## Options

| Option | Protection | Trade-off |
| --- | --- | --- |
| OS-managed volume encryption | Mitigates disclosure from offline access to covered media. BitLocker is a Windows option and LUKS2 is a Linux option. | Preserves the schema, indexes and financial calculations. Protection depends on each volume and its lock state. Exports, snapshots and dumps copied elsewhere need coverage at the destination. |
| Established file encryption | Protects an export or backup independently of storage after it leaves the machine. An established recipient-based tool such as age is a candidate for off-volume backups. | Requires custody and recovery of decryption identities. Encryption must precede transfer to an untrusted destination. Keep any plaintext staging on approved protected storage. |
| PostgreSQL column encryption through pgcrypto | Limits at-rest exposure of selected fields. | The server handles plaintext and keys. Encrypting queryable financial fields would require changes to queries, indexes and reporting. WAL and other data outside those fields need separate coverage. |
| Application-layer field encryption | Can keep selected field plaintext outside the database when keys stay in the application trust boundary. | Changes storage and query semantics and introduces key distribution, migrations and recovery obligations. Amounts used in balance checks, reconciliation and reporting make this a poor default for the current application. |

[PostgreSQL encryption options](https://www.postgresql.org/docs/18/encryption-options.html) ·
[Microsoft BitLocker overview](https://learn.microsoft.com/en-us/windows/security/operating-system-security/data-protection/bitlocker/) ·
[Red Hat LUKS guide](https://docs.redhat.com/en/documentation/red_hat_enterprise_linux/9/html/security_hardening/encrypting-block-devices-using-luks_security-hardening) ·
[age project](https://github.com/FiloSottile/age)

## Proposed approach

Use OS-managed encryption for storage that holds the live database and local financial outputs.
Retain restrictive OS permissions and a dedicated database role. Use independent file
encryption for backup copies destined for media or locations whose volume protection is
outside the operator's control. Keep PostgreSQL aggregates and Flyway migrations unchanged.
The CLI gains no cryptographic primitive, encryption dependency, or key store in this activity.

Volume encryption addresses offline media exposure. Mounted data remains readable to authorized
processes and potentially to an attacker who compromises the operator or administrator.
Neither layer replaces trusted database administration, secure transport or restore verification.
A digest detects a change relative to a trusted reference and provides no confidentiality.

## Key ownership and recovery

The operator or platform administrator owns volume recovery material and any backup decryption
identities. Keep protected recovery copies apart from the ciphertext and host, with access
limited to designated custodians. Keep private material out of Git, logs and application
configuration. Track which recovery material corresponds to each volume and retained backup.
A rotation plan must preserve access to retained backups until expiration or verified
re-encryption. Loss of all usable recovery material can render the corresponding data
unrecoverable. Activity 95 verified the portable custody workflow with synthetic data. See
the [key-management procedure](../security/key-management.md) for the evidence and remaining
deployment checks.

## Verification

- Checked the application configuration and migrations for an application or database
  column-encryption policy. The current schema and CSV/JSON paths have no such encryption.
- On a temporary PostgreSQL 18.7 instance, a plain SQL dump contained a synthetic marker,
  and a custom archive restored the same marker into a separate temporary database without
  an archive key. PostgreSQL documents the custom format's compression. Treat both formats as
  confidential plaintext for storage planning. [PostgreSQL pg_dump](https://www.postgresql.org/docs/18/app-pgdump.html)
- Windows reported insufficient privileges to read the BitLocker protection status. The
  workstation's volume encryption remains unverified. No host encryption settings or keys
  were changed. No real financial data was used.
