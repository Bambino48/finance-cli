# Activity 119 — Final repository audit

The public repository is `Bambino48/finance-cli`, licensed Apache-2.0.
Its default branch is `main`, at commit `fc8e2c7` during this audit.
Activities 106–118 are local working-tree changes based on that commit.
The sixth milestone needs its own published release revision.

## GitHub observations at activity 119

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

## Items identified at activity 119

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
smoke-test transcripts. Portfolio screenshots were completed during closeout.

## Verified publication and branch protection

[FinanceCLI v0.4.0](https://github.com/Bambino48/finance-cli/releases/tag/v0.4.0)
was published on December 26, 2026 from commit `3e36f92`. The published ZIP,
tarball, JSON and XML SBOMs and SHA256SUMS match the five verified local files.

The [CI run on the release revision](https://github.com/Bambino48/finance-cli/actions/runs/51957756305)
passed on Ubuntu, failed when PowerShell parsed the unquoted Maven profile
list on Windows, and was cancelled before starting any step on macOS.
Commit `27398c6` quoted the profile argument on `main`. Its
[GitHub Actions run](https://github.com/Bambino48/finance-cli/actions/runs/51996922905)
passed on Windows, Ubuntu 24.04 and native macOS, including the package launcher checks.

GitHub's branch protection API confirmed all three required checks on `main`,
bound to the GitHub Actions app and enforced for administrators.

- `Verify on Java 25 (windows-latest)`
- `Verify on Java 25 (ubuntu-24.04)`
- `Verify on Java 25 (macos-latest)`

The CI correction and branch protection were applied after publication.
The release tag continues to identify commit `3e36f92`.

## Post-merge CI verification

[PR #1](https://github.com/Bambino48/finance-cli/pull/1) merged the release
documentation into `main` at commit `a6d6ea9`. Windows and Ubuntu passed on
the first attempt. GitHub reported capacity constraints for hosted macOS
ARM64 runners. The first two macOS attempts were cancelled without an
assigned runner or any executed steps.

On December 27, 2026, a rerun of only the macOS job acquired a runner and
passed the Java 25 verification and tarball launcher checks. The
[third attempt](https://github.com/Bambino48/finance-cli/actions/runs/52008203141/attempts/3)
concluded successfully with all three required checks:

| Platform | Result | Duration |
| --- | --- | --- |
| Windows | Passed on the original attempt | 1 min 19 s |
| Ubuntu 24.04 | Passed on the original attempt | 59 s |
| macOS | Passed on the targeted rerun | 1 min 06 s |

The `v0.4.0` tag still pointed to `3e36f92` and GitHub still listed the
existing `v0.4.0` release as latest.

## macOS runner change and PR #2 verification

[PR #2](https://github.com/Bambino48/finance-cli/pull/2) was marked ready for
review and squash-merged into `main` at commit `dac5eab`. After repeated
macOS ARM64 runner allocation failures on the PR, the workflow switched the
macOS job from `macos-latest` to the hosted `macos-15-intel` runner (x64).
The required check still reports as `Verify on Java 25 (macos-latest)`.

The [CI run on the merge commit](https://github.com/Bambino48/finance-cli/actions/runs/52168956470)
passed the Java 25 verification and package launcher checks on all three
platforms:

| Platform | Result | Duration |
| --- | --- | --- |
| Windows | Passed | 1 min 31 s |
| Ubuntu 24.04 | Passed | 59 s |
| macOS 15 Intel | Passed | 1 min 55 s |

The release tag `v0.4.0` still pointed to `3e36f92`, and `v0.4.0` remained
the latest published release.

## PR #3 verification on main

[PR #3](https://github.com/Bambino48/finance-cli/pull/3) was marked ready for
review and squash-merged into `main` at commit `86de735`, integrating the
updated progress log and final audit. The
[CI run on the merge commit](https://github.com/Bambino48/finance-cli/actions/runs/52171227433)
passed all three required Java 25 and package launcher checks.

| Platform | Result | Duration |
| --- | --- | --- |
| Windows | Passed | 1 min 12 s |
| Ubuntu 24.04 | Passed | 52 s |
| macOS 15 Intel | Passed | 1 min 37 s |

## PR #4 verification on main

[PR #4](https://github.com/Bambino48/finance-cli/pull/4) was marked ready for
review and squash-merged into `main` at commit `fcfe2b5`, integrating the
updated progress log and final audit. The
[CI run on the merge commit](https://github.com/Bambino48/finance-cli/actions/runs/52173003150)
passed all three required Java 25 checks, including the package launcher
checks.

| Platform | Result | Duration |
| --- | --- | --- |
| Windows | Passed | 1 min 08 s |
| Ubuntu 24.04 | Passed | 55 s |
| macOS 15 Intel | Passed | 2 min 04 s |

## Portfolio screenshots

The screenshot requirement is complete. The [README portfolio section](../../README.md#portfolio-demonstration)
includes three PNGs made from actual FinanceCLI v0.4.0 terminal output with synthetic
data in a disposable PostgreSQL database. They cover CSV import and matching, an
EUR-to-XOF transfer, and a compensating reversal with zero reconciliation
discrepancies. The images were checked for readability and contain no credentials
or local paths.

## Portfolio publication and PR #7 verification

The [portfolio ZIP](https://github.com/Bambino48/finance-cli/releases/download/v0.4.0/FinanceCLI-v0.4.0-Portfolio.zip)
is a supplementary asset on the existing v0.4.0 release. It contains the French
and English PDF briefs, three screenshots and a page of useful links. The
anonymous download returned HTTP 200 and matched the local ZIP's SHA-256
digest, `38a05aa092d31fef9b118c769271004efef000bddcedf9d6f19972051e8b571c`.

[PR #7](https://github.com/Bambino48/finance-cli/pull/7) added the download to
the [public README portfolio section](../../README.md#portfolio-demonstration)
and was squash-merged into `main` at `6a11893`. The link was verified in the
rendered GitHub README. The [CI run on main](https://github.com/Bambino48/finance-cli/actions/runs/52197664976)
passed all three required checks.

| Platform | Result | Duration |
| --- | --- | --- |
| Windows | Passed | 1 min 26 s |
| Ubuntu 24.04 | Passed | 1 min |
| macOS 15 Intel | Passed | 1 min 52 s |

The `v0.4.0` tag still pointed to `3e36f92`, and v0.4.0 remained the latest
published release.
