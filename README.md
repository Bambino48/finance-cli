# FinanceCLI

FinanceCLI is a secure, extensible command-line application for managing personal finances locally. It is being built as part of the Software Engineering Masterclass portfolio.

> [!IMPORTANT]
> The financial engine and PostgreSQL adapters are implemented and tested. The command-line entry point currently provides help and version information.

## Run the CLI

With Java 25, build and run the executable JAR from PowerShell:

```powershell
.\mvnw.cmd --batch-mode clean verify
java -jar target/finance-cli-0.1.0-SNAPSHOT-cli.jar --help
java -jar target/finance-cli-0.1.0-SNAPSHOT-cli.jar --version
```

These commands require no PostgreSQL connection or credentials.

## Product goals

- Keep financial data local and under the user's control.
- Represent money exactly and preserve financial invariants.
- Offer a clear, scriptable and cross-platform CLI.
- Provide auditable persistence, backup and restore workflows.
- Maintain a professional, reproducible and security-conscious build.

## Planned technology baseline

- Java 25 LTS
- Maven with Maven Wrapper
- Picocli
- PostgreSQL through JDBC
- JUnit and property-based testing
- GitHub Actions

Dependencies will be introduced progressively and pinned only after compatibility, license and security review.

## Architecture

FinanceCLI follows a pragmatic hexagonal architecture. The domain model must not depend on Picocli, JDBC, PostgreSQL, file formats or operating-system APIs.

See the [architecture overview](docs/architecture/README.md), [domain model](docs/architecture/domain-model.md), [relational model](docs/database/relational-model.md) and accepted decisions in [docs/adr](docs/adr/).

## Status

See [PROGRESS.md](docs/learning/PROGRESS.md) for verified progress, test results and remaining work.

## Build

The project targets Java 25 LTS. From PowerShell, run:

```powershell
.\mvnw.cmd verify
```

The current JAR contains the in-memory financial domain engine but is not yet an executable CLI.

## Security and privacy

Never commit real financial information, database dumps, exports, backups, credentials or cryptographic keys. Use synthetic data only. Please read [SECURITY.md](SECURITY.md) before reporting a vulnerability.

## Contributing

Development conventions and the local workflow are documented in [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE).
