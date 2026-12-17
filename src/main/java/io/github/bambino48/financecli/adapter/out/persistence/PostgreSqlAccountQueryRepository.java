package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.in.ListAccountsQuery;
import io.github.bambino48.financecli.application.port.out.AccountQueryRepository;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Money;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.sql.DataSource;

/** PostgreSQL read adapter for bounded deterministic account pages. */
public final class PostgreSqlAccountQueryRepository implements AccountQueryRepository {
    private static final String SELECT_PAGE = """
            SELECT id, display_name, currency_code, currency_fraction_digits, balance_minor
            FROM accounts
            ORDER BY normalized_name, id
            LIMIT ? OFFSET ?
            """;

    private final DataSource dataSource;
    private final MinorUnitMoneyCodec moneyCodec;

    public PostgreSqlAccountQueryRepository(DataSource dataSource) {
        this(dataSource, new MinorUnitMoneyCodec());
    }

    PostgreSqlAccountQueryRepository(DataSource dataSource, MinorUnitMoneyCodec moneyCodec) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource must not be null");
        this.moneyCodec = Objects.requireNonNull(moneyCodec, "moneyCodec must not be null");
    }

    @Override
    public List<Account> findAccounts(ListAccountsQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(SELECT_PAGE)) {
            statement.setInt(1, query.limit());
            statement.setInt(2, query.offset());
            try (ResultSet result = statement.executeQuery()) {
                List<Account> accounts = new ArrayList<>();
                while (result.next()) {
                    accounts.add(mapAccount(result));
                }
                return List.copyOf(accounts);
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private Account mapAccount(ResultSet result) throws SQLException {
        Currency currency =
                Currency.getInstance(result.getString("currency_code").strip());
        Money balance =
                moneyCodec.decode(result.getLong("balance_minor"), currency, result.getInt("currency_fraction_digits"));
        return new Account(
                new AccountId(result.getObject("id", UUID.class)),
                new AccountName(result.getString("display_name")),
                currency,
                balance);
    }
}
