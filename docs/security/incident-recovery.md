# Restore and incident recovery

Use a trusted FinanceCLI backup and the SHA-256 recorded when the archive was trusted.
Keep the original database, backup and recovery material available through validation.
A checksum obtained from the same untrusted source as the archive does not establish provenance.
PostgreSQL archives can contain executable database definitions. Restore only archives whose
source and custody are trusted. [PostgreSQL pg_restore](https://www.postgresql.org/docs/18/app-pgrestore.html)

## Recover into an isolated database

1. Stop writes to the incident database or isolate it according to the incident response
   procedure. Record the last known good backup and the expected recovery point.
2. Provision a new empty PostgreSQL database on loopback using an authorized recovery role.
   Keep ordinary users and applications disconnected. The role needs privileges to create
   the schema and objects. Keep the FinanceCLI database name set to the original source
   database while invoking restore. Set the explicit target name to the recovery database.
3. Retrieve the GnuPG recovery identity from approved custody. Verify the expected
   SHA-256 against the trusted backup inventory. Run:

   ```powershell
   java -jar target/finance-cli-0.4.0-cli.jar restore --file backups/finance.dump.gpg --target-database finance_recovery --sha256 '<trusted digest>' --pg-restore '<absolute pg_restore path>' --gpg '<absolute gpg path>' --keyring '<absolute recovery GnuPG home>'
   ```

4. After restore succeeds, point a separate test CLI environment at the recovery database.
   Run `init` to validate the migration history and apply any approved pending migrations,
   `journal verify` for the accounting entries and `journal reconcile` for all accounts.
   Compare known balances, representative history, operation counts and the expected recovery
   point with the incident record. Check the configured database role and grants before use.
5. Approve cutover after validation. Change the production configuration to the recovered
   database during the maintenance window and retain the previous database and backup under
   the incident retention policy. If validation or cutover fails, keep the original frozen,
   keep writes disabled and prepare another isolated recovery database or select a different
   trusted recovery point.

## Restore behavior

FinanceCLI makes a private temporary copy of the encrypted bytes, verifies authenticated
decryption, archive readability and the trusted digest, then streams the same copy to
`pg_restore`. It writes no plaintext dump file. The database target is explicit and must
be distinct from the configured source. A database advisory lock prevents two FinanceCLI
restores from claiming the same target simultaneously. The target check refuses existing
user schemas and public data objects. Keep the target isolated from unrelated writers.

The restore uses one PostgreSQL transaction, without dropping existing objects or recreating
the database. It assigns ownership according to the recovery role and skips archive grants.
Cluster roles, other schemas and operational permissions are managed separately. An ordinary
restore error rolls back the transaction. If the client loses its connection and the outcome
is uncertain, inspect the recovery database before deciding whether to retry or cut over.
