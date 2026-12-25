# Milestone 5 dependency security review

On 2026-12-24 UTC, the Maven Wrapper resolved 23 project dependencies: 10 compile,
2 runtime and 11 test dependencies. The pgJDBC 42.7.15 archive identified four
additional embedded components under its versioned license paths. Representative
classes for all four are present in the rebuilt executable CLI JAR. Representative
JUnit, AssertJ and Byte Buddy classes are absent from that JAR.

| Scope | Components queried | OSV matches |
| --- | ---: | --- |
| Maven compile and runtime | 12 | None |
| Maven test | 11 | None |
| Embedded in pgJDBC | 4 | Two matches for one advisory |

The two embedded matches are `com.ongres.scram:scram-client` and
`com.ongres.scram:scram-common` at 3.2, both for
[GHSA-p9jg-fcr6-3mhf](https://github.com/advisories/GHSA-p9jg-fcr6-3mhf).
The [pgJDBC maintainer advisory](https://github.com/pgjdbc/pgjdbc/security/advisories/GHSA-j92g-9f8w-j867)
states that pgJDBC 42.7.12 introduced its own channel-binding enforcement,
independent of the bundled SCRAM version. FinanceCLI resolves 42.7.15, so the
matches are covered by the driver fix for this usage. The raw OSV matches
remain in the local report. This disposition is based on the vendor advisory
and the selected driver version. TLS channel binding was outside the test scope.

## Evidence and limits

- `mvnw.cmd -o dependency:tree dependency:list -DoutputFile=target/activity-103-dependencies.txt verify`
  passed Maven dependency convergence, 334 unit tests, coverage, Spotless and
  Checkstyle. One POSIX test was skipped on Windows.
- [OSV batch queries](https://google.github.io/osv.dev/api/) used only public Maven
  coordinates and versions. All 27 queries returned results. The versioned
  inventory and raw match IDs are recorded locally in `target/activity-103-osv.json`.
- Maven build plugins and their own dependencies, the JDK, PostgreSQL server and
  utilities, and GnuPG require separate review. A recurring scan and SBOM remain
  open.
- Activity 104 corrected the packaging observation. The four versioned pgJDBC
  license files are present in the executable distributed in the ZIP. The earlier
  archive search used an incorrect path pattern. `DistributionLicensesIT` compares
  the packaged executable with the attached CLI JAR and checks the embedded license
  contents against the source pgJDBC JAR.
