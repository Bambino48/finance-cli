# Java 25 runtime validation

- Validation date: 2026-12-17
- Distribution: Eclipse Temurin
- Runtime: OpenJDK 25.0.5.1+2 LTS, 64-bit HotSpot
- Maven: project wrapper distributing Maven 3.10.3

## Method

The build process received a process-scoped `JAVA_HOME` and a matching first `PATH` entry for the installed Temurin 25 JDK. User and machine environment variables were not changed. The canonical command was then run from the repository root:

```powershell
.\mvnw.cmd --batch-mode clean verify
```

## Observed result

- Build: success.
- Compilation: 27 production and 17 test source files with Java release 25.
- Tests: 78 run, 0 failures, 0 errors and 0 skipped.
- JaCoCo: every blocking coverage check met.
- Spotless: 30 documentation files and 44 Java files clean on the final documented state.
- Checkstyle: 0 violations.
- Enforcer: Maven version, Java version and dependency convergence rules passed.

## Boundary

This closes the missing actual-Java-25 validation for the local in-memory engine. It does not replace the still-required GitHub Actions run on the exact release candidate. Direct global `java` command resolution remains mixed on this workstation, so canonical builds must continue to select the intended JDK explicitly until the user chooses to change global environment settings.
