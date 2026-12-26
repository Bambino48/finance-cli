# Activity 119 — Final repository audit

The public repository is `Bambino48/finance-cli`, licensed Apache-2.0.
Its default branch is `main`, at commit `fc8e2c7` during this audit.
Activities 106–118 are local working-tree changes based on that commit.
The sixth milestone needs its own published release revision.

## GitHub observations

| Check | Result |
| --- | --- |
| Latest release | v0.3.0. The downloaded ZIP matches the published SHA-256 sidecar and GitHub's asset digest. |
| Latest run on main | Failed on JaCoCo. Instruction and line coverage were below 95%. The job ran on the v0.3.0 source revision. |
| Main branch rules | GitHub reports the branch as unprotected and returns no active rules for main. |
| Actions permissions | Default token read access. The setting for Actions approval of pull requests is disabled. |
| Security settings | Secret scanning and push protection enabled. Dependabot security updates disabled. |
| Repository presentation | Product description and license are present. The topics list is empty. |

[Repository](https://github.com/Bambino48/finance-cli) ·
[Published release](https://github.com/Bambino48/finance-cli/releases/tag/v0.3.0) ·
[Latest main CI run](https://github.com/Bambino48/finance-cli/actions/runs/51866913502)

## Sixth milestone evidence

| Area | Verified evidence |
| --- | --- |
| Architecture and security | [Architecture diagram](../architecture/README.md), [audit](../architecture/milestone-06-audit.md), ADRs and [threat model](../security/threat-model.md). |
| Tests and coverage | Local Maven report evidence, prior live PostgreSQL scenarios, reproducible properties and a PIT campaign with 250 of 279 mutants killed. [Test strategy](../testing/strategy.md) |
| Performance | Synthetic PostgreSQL baseline and before/after reconciliation measurements. [Performance report](../testing/performance-baseline.md) |
| Distribution | Windows ZIP and Unix tarball, launch checks on Windows and Ubuntu WSL, CycloneDX inventories and an earlier five-artifact reproducibility check. The tarball was added after that check. |
| User documentation | English README, installation and upgrade guide, and two verified scenarios using [synthetic terminal demonstrations](../demonstrations.md). |
| Local workflow | Actionlint passed. Hosted Windows, Ubuntu and macOS runs of the current matrix remain unverified. |
| Working-tree hygiene | Git whitespace checks passed. The filename review found no database dumps, archives or key files among tracked or unignored paths. A pattern scan found no matches for the selected credential markers. |

## Open items before final publication

- Confirm the final version and verify the exact release ZIP, tarball, SBOM and
  checksums from a clean release revision. The current local build still uses 0.3.0.
- Obtain a hosted CI result for that revision, including a native macOS launch.
- Decide whether to configure a branch rule requiring the verified CI checks.
- The portfolio asks for authentic screenshots, result badges and a public
  roadmap. The working tree has a progress journal and terminal demonstrations.
  The README has no result badges, and the audit found no screenshot files or
  dedicated roadmap.

The audit reran the local Maven quality, SBOM and distribution checks in
a fresh build directory. FINANCE-QG-001 passed with 352 unit tests and the
distribution license test. One POSIX-specific unit test was skipped under Windows.

## Activity 120 — Release preparation

The proposed 0.4.0 candidate has a dedicated distribution guide, draft release
notes, a roadmap and a README badge backed by the actual main workflow.
Two fresh builds on Windows passed FINANCE-QG-001 with 352 unit tests each.
The two JARs, two archives and two CycloneDX files matched byte for byte.
The ZIP and tarball passed content checks. Windows and Ubuntu WSL launched
the candidate and returned version and command help successfully.

The four release assets and verified SHA256SUMS manifest are under
`target/activity-120-release/`. That directory also holds real terminal
smoke-test transcripts. Portfolio screenshots remain open.

Version 0.4.0 was approved and the four release assets were reverified. A hosted CI run on the release revision
and native macOS launch remain pending. The proposed main branch rule would
require the three workflow checks once GitHub has recorded them. Repository
settings and publication remain pending authorization.
