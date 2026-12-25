# Milestone 5 readiness audit

The local 0.3.0 distribution consolidates activities 91–104. Publication remains pending.

| Area | Evidence | Remaining scope |
| --- | --- | --- |
| Threat model and local file protection | [Threat model](../security/threat-model.md), [risk register](../security/risk-register.md) and [permissions review](../security/local-permissions-audit.md). Export permissions, existing destinations and cleanup have regression coverage. | Operators configure directory ACLs and storage protection. |
| Encryption and key custody | [Storage ADR](../adr/0010-protect-financial-data-at-rest.md), [key-management procedure](../security/key-management.md) and activity 104's synthetic key rotation and recovery run. | Verify volume protection and recovery custody in the deployment environment. |
| CLI and persistence boundaries | Activity 104 tested SQL text handling, CSV and terminal output, diagnostic redaction and audit events. | Production transport and audit-log custody are operational controls. |
| Backup and recovery | Activity 104 used PostgreSQL and GnuPG against disposable source and recovery databases. It covered encrypted backup verification, damaged archive rejection, concurrent restore protection and recovery. [Incident procedure](../security/incident-recovery.md) covers validation and cutover. | Validate the recovery point and grants before a production cutover. |
| Financial integrity | Activity 104 exercised competing transfers, accounting reconciliation and corrupted stored precision. The migration tree matches tag `v0.2.0`. | Existing deployments still run `init` to validate migration history. |
| Dependencies and licenses | [Dependency review](../security/dependency-review.md) records OSV results for 23 resolved libraries and four bundled pgJDBC components, including the driver fix assessment. The distribution test compares bundled licenses against the driver archive. | Recurring scanning, an SBOM and build-tool and platform coverage remain open. |

## Local verification

- Activity 104 ran 334 passing unit tests and 33 passing integration tests on
  synthetic data, including 32 PostgreSQL tests. One POSIX-specific unit test
  was skipped on Windows.
- Activity 105 rebuilt the distribution with the milestone 5 guide. The local
  Maven run repeats the unit suite and the distribution license test. The
  candidate check verifies ZIP structure, entry CRCs, the ZIP SHA-256 using two
  implementations, and the extracted CLI version and backup/restore help.
- The versioned distribution and matching checksum are
  `target/finance-cli-0.3.0-distribution.zip` and
  `target/finance-cli-0.3.0-distribution.zip.sha256`.
- The local Git review checked whitespace, migration changes and common
  operational artifact extensions. An independent release signature and a
  secret scan of the final staged release revision remain pending.

See the [distribution guide](milestone-05-distribution.md) and
[draft release notes](milestone-05-release-draft.md).
