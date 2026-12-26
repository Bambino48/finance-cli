package io.github.bambino48.financecli.bootstrap;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCategoryRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlFinancialUnitOfWork;
import io.github.bambino48.financecli.application.port.in.TransferFundsUseCase;
import io.github.bambino48.financecli.application.service.ImportTransactionsService;
import io.github.bambino48.financecli.application.service.TransferFundsService;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.TransactionId;
import io.github.bambino48.financecli.domain.model.TransferId;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;

/** Production PostgreSQL configuration and use-case wiring. */
public final class PostgreSqlComposition {
    private PostgreSqlComposition() {}

    public static ImportTransactionsService importTransactions(DataSource source, Clock clock) {
        var accounts = new PostgreSqlAccountRepository(source);
        var categories = new PostgreSqlCategoryRepository(source);
        return new ImportTransactionsService(
                name -> accounts.findByName(name).flatMap(account -> accounts.findById(account.id())),
                (name, type) -> categories.findIdByNameAndType(name, type).flatMap(categories::findById),
                new PostgreSqlFinancialUnitOfWork(source),
                () -> new TransactionId(UUID.randomUUID()),
                clock);
    }

    public static Transfers transfers(DataSource source, Clock clock) {
        var accounts = new PostgreSqlAccountRepository(source);
        return new Transfers(
                accounts::findByName,
                new TransferFundsService(
                        accounts,
                        new PostgreSqlFinancialUnitOfWork(source),
                        () -> new TransferId(UUID.randomUUID()),
                        clock));
    }

    public record Transfers(Function<AccountName, Optional<Account>> accounts, TransferFundsUseCase useCase) {}

    public static PGSimpleDataSource dataSource(java.util.Map<String, String> env) {
        String database = required(env, "FINANCECLI_DB_NAME");
        String user = required(env, "FINANCECLI_DB_USER");
        String password = required(env, "FINANCECLI_DB_PASSWORD");
        int port;
        try {
            port = Integer.parseInt(env.getOrDefault("FINANCECLI_DB_PORT", "5432"));
            java.util.Objects.checkIndex(port - 1, 65535);
        } catch (NumberFormatException | IndexOutOfBoundsException exception) {
            throw new ConfigurationException();
        }
        PGSimpleDataSource source = new PGSimpleDataSource();
        source.setServerNames(new String[] {"127.0.0.1"});
        source.setPortNumbers(new int[] {port});
        source.setDatabaseName(database);
        source.setUser(user);
        source.setPassword(password);
        source.setCurrentSchema("financecli");
        source.setConnectTimeout(5);
        source.setSocketTimeout(10);
        source.setOptions("-c statement_timeout=5000 -c lock_timeout=3000");
        return source;
    }

    private static String required(java.util.Map<String, String> env, String name) {
        return java.util.Optional.ofNullable(env.get(name))
                .filter(java.util.function.Predicate.not(String::isBlank))
                .orElseThrow(() -> new ConfigurationException());
    }

    public static final class ConfigurationException extends RuntimeException {}
}
