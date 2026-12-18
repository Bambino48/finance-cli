package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.out.AccountRepository;
import io.github.bambino48.financecli.application.port.out.RepositoryCreateResult;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Money;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Currency;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;

/** PostgreSQL account persistence backed by the versioned V001 schema. */
public final class PostgreSqlAccountRepository implements AccountRepository {
    private static final String SELECT_BY_NAME = """
            SELECT id, display_name, currency_code, currency_fraction_digits, balance_minor, version
            FROM accounts
            WHERE normalized_name = ?
            """;
    private static final String INSERT = """
            INSERT INTO accounts
                (id, display_name, normalized_name, currency_code,
                 currency_fraction_digits, balance_minor, version)
            VALUES (?, ?, ?, ?, ?, ?, 0)
            """;
    private static final String SELECT_BY_ID = """
            SELECT display_name, currency_code, currency_fraction_digits, balance_minor, version
            FROM accounts
            WHERE id = ?
            """;

    private final DataSource dataSource;
    private final MinorUnitMoneyCodec moneyCodec;

    public PostgreSqlAccountRepository(DataSource dataSource) {
        this(dataSource, new MinorUnitMoneyCodec());
    }

    PostgreSqlAccountRepository(DataSource dataSource, MinorUnitMoneyCodec moneyCodec) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource must not be null");
        this.moneyCodec = Objects.requireNonNull(moneyCodec, "moneyCodec must not be null");
    }

    @Override
    public Optional<VersionedAccount> findById(AccountId id) {
        Objects.requireNonNull(id, "id must not be null");
        return find(SELECT_BY_ID, id.value());
    }

    public Optional<Account> findByName(AccountName name) {
        return find(SELECT_BY_NAME, name.normalizedKey()).map(VersionedAccount::account);
    }

    private Optional<VersionedAccount> find(String sql, Object key) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, key);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                Currency currency =
                        Currency.getInstance(result.getString("currency_code").strip());
                Money balance = moneyCodec.decode(
                        result.getLong("balance_minor"), currency, result.getInt("currency_fraction_digits"));
                AccountId id = key instanceof java.util.UUID uuid
                        ? new AccountId(uuid)
                        : new AccountId(result.getObject("id", java.util.UUID.class));
                Account account = new Account(id, new AccountName(result.getString("display_name")), currency, balance);
                return Optional.of(new VersionedAccount(account, result.getLong("version")));
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    @Override
    public RepositoryCreateResult addIfNameAvailable(Account account) {
        Objects.requireNonNull(account, "account must not be null");
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(INSERT)) {
            statement.setObject(1, account.id().value());
            statement.setString(2, account.name().value());
            statement.setString(3, account.name().normalizedKey());
            statement.setString(4, account.currency().getCurrencyCode());
            statement.setInt(5, account.currency().getDefaultFractionDigits());
            statement.setLong(6, moneyCodec.encode(account.balance()));
            statement.executeUpdate();
            return RepositoryCreateResult.CREATED;
        } catch (SQLException exception) {
            return PostgreSqlExceptionTranslator.creationFailure(
                    exception, "accounts_pkey", "accounts_normalized_name_unique");
        }
    }
}
