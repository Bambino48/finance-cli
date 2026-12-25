# Backup and volume key management

Activity 95 defines operational custody for the data-at-rest approach in
[ADR 0010](../adr/0010-protect-financial-data-at-rest.md). FinanceCLI has no key store.
The operator or designated custodian manages keys outside the CLI and repository.

## Inventory and storage

| Material | Primary storage | Recovery copy and access |
| --- | --- | --- |
| BitLocker recovery material | Use the platform's managed recovery destination or an approved vault. Record the volume and recovery protector identifier. | Keep a protected copy available from a separate device or authorized account. Confirm the recovery identifier against the volume. |
| LUKS unlock material | Keep unlock credentials under the authorized operator or platform administrator. | Maintain an independently recoverable credential using the platform's key-slot workflow. Protect any header backup, record its version and keep it apart from the encrypted device. |
| Portable backup recipient | Keep the verified public recipient and its fingerprint in the backup configuration. Verify the fingerprint via a trusted channel before activation. | Keep an encrypted copy of the private decryption identity in approved offline or separately controlled storage. Keep its unlock material under separate authorized custody. |

Track volume or archive identifier, fingerprint or recovery identifier, version, custodians,
activation date, retention period and last restoration result. The inventory contains no
private keys, passphrases or recovery passwords. Keep these out of Git, shell command arguments,
logs and application configuration. On POSIX, restrict secret directories and files to the owner.
On Windows, use a protected directory and confirm its ACL. Store backup ciphertext apart from
the recovery material and preserve access if the original host or account is unavailable.
[Microsoft BitLocker recovery](https://learn.microsoft.com/en-us/windows/security/operating-system-security/data-protection/bitlocker/recovery-overview) ·
[Red Hat LUKS guide](https://docs.redhat.com/en/documentation/red_hat_enterprise_linux/9/html/security_hardening/encrypting-block-devices-using-luks_security-hardening)

## Rotation and retirement

1. Provision the replacement with the approved tool. Verify its identifier, its recovery copy
   and an isolated recovery attempt before changing the active configuration.
2. Direct new portable backups to the replacement recipient. Record the key version for
   each archive and confirm a newly written backup can be restored.
3. Retain the previous decryption identity in restricted, recovery-only custody while any
   archive depends on it. For a retained archive that must move, create a new encrypted
   copy and verify its restored contents before retiring the original according to retention.
4. For a volume, use its platform-supported protector or key-slot workflow. Confirm
   unlock and recovery with the replacement before removing the previous protector or slot.
   Rotating an unlock credential does not necessarily replace the volume data-encryption key.
5. Rotate after a custody change or suspected compromise. A new key cannot restore
   confidentiality to copies already exposed under a compromised key. Assess affected
   backups, copies and prior credentials before retiring the old material.

## Recovery

Use the inventory to locate the relevant recovery material and verify the identifier before use.
Restore on a trusted isolated system to a protected destination. For a portable backup, verify
the expected contents after decryption and then verify the database restoration under the backup
workflow. For a volume, use the platform recovery procedure and record the result without
recording any secret. A lost primary key is recoverable only while an authorized recovery copy
or another usable protector remains. Loss of all usable material can make retained ciphertext
unrecoverable.

## Executable evidence

Run `bash scripts/verify-backup-key-lifecycle.sh` on Linux or Ubuntu WSL with GnuPG.
The script uses separate disposable keyrings and synthetic financial rows. It verifies private
directory and file permissions, new and old recipient isolation, failure with an empty keyring,
recovery from a passphrase-protected escrow export and re-encryption with the new recipient.
It compares exact fixture contents and removes the temporary workspace on exit.

The drill validates the portable backup custody workflow with GnuPG. The test's escrow copy
and unlock material are isolated within a temporary workspace. Production requires separate
custody. Activity 99 uses GnuPG for portable backups. Native BitLocker/LUKS recovery and production
key custody require their own deployment verification. [GnuPG manual](https://www.gnupg.org/documentation/manuals/gnupg/OpenPGP-Key-Management.html)
