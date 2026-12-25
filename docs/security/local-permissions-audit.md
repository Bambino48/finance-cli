# Local permission audit

Activity 92 reviewed the FinanceCLI 0.2.0 file boundary on Windows with Java 25 and synthetic
fixtures on NTFS. The review covered files read or created by the CLI and relevant Git exclusions.

| Surface | Evidence | Result |
| --- | --- | --- |
| Export temporary file | `PrivateExportFileTest` inspects the ACL before the writer callback inserts data. | The empty temporary file grants access to its owner in the observed Java ACL. The final pathname is absent at that point. |
| Published CSV or JSON | Both formats use `PrivateExportFile`. Tests inspect the ACL, existing-file refusal and cleanup after a write failure. | The completed file preserves the owner ACL. An existing destination stays intact, and a failed write leaves no partial export. |
| Export directory | The adapter resolves the parent directory and relies on local filesystem permissions and hard-link support. | Parent directory ownership and sharing are operational assumptions. The file ACL alone does not protect directory entries. |
| Imported CSV | `TransactionCsvImport` opens a regular input file for reading. Parser tests reject non-file input. | Input permissions are inherited from the file selected by the operator. The CLI does not change them. |
| Credentials and database files | The CLI reads database credentials from its process environment. The PostgreSQL server manages its own storage. | The permissions of production service directories, credentials, logs and backups require deployment-level review. |
| Git exclusions | `git check-ignore -vn --no-index` checked sample paths without creating files. | Standard imports, exports, backups and environment-file paths are ignored. Root-level `audit.dump` and `.pgpass` do not match current ignore rules. |

## Test evidence and follow-up

`mvnw.cmd --batch-mode spotless:apply verify` passed with 316 tests and the JaCoCo, Spotless
and Checkstyle gates. The export regression checks the temporary file and published file
with Java's ACL view on NTFS. A POSIX assertion checks mode `0600` when run on a POSIX
filesystem. POSIX execution, a second OS identity and production PostgreSQL storage ACLs
were outside this local run.

## Activity 93 follow-up

Git exclusions now cover `.dump` files, `.pgpass` and `pgpass.conf`. Migration SQL remains
visible to Git. The export adapter checks directory ownership and rejects group-writable or
other-writable POSIX directories. It opens the temporary export without following a final
symbolic link and verifies its private permissions before writing and before publishing.
The NTFS directory ACL still needs to be managed by the operator. Keep financial exports in
an unshared directory. The permissions of imported files and PostgreSQL service storage
remain the responsibility of their owner.

Verification passed on Windows NTFS, including the ACL-change regression. A separate
Ubuntu WSL test compiled and exercised the adapter on its Linux filesystem. It checked
shared-directory rejection, mode 0600, and cleanup when permissions changed before publication.
