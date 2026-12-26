package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.in.ReadAccountReconciliation;
import io.github.bambino48.financecli.domain.model.AccountId;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

/** Compares account balances and the full journal projection within one database snapshot. */
public final class PostgreSqlAccountReconciliation implements ReadAccountReconciliation {
    // An original and its compensating entry sum to zero. Exclude the pair
    // before aggregation, and only project the asset movements we need.
    private static final String QUERY = """
            WITH selected_accounts AS (
                SELECT id, currency_code, currency_fraction_digits, balance_minor FROM accounts %s
            ), movements AS (
                SELECT t.account_id, CASE t.transaction_kind WHEN 'INCOME' THEN t.amount_minor
                    ELSE -t.amount_minor END AS delta
                FROM effective_external_transactions t %s
                UNION ALL
                SELECT t.source_account_id, -t.amount_minor
                FROM transfers t %s
                WHERE NOT EXISTS (SELECT FROM operation_reversals r WHERE r.transfer_id = t.id)
                UNION ALL
                SELECT t.destination_account_id, t.credited_amount_minor
                FROM transfers t %s
                WHERE NOT EXISTS (SELECT FROM operation_reversals r WHERE r.transfer_id = t.id)
            ), totals AS (
                SELECT account_id, SUM(delta) AS journal_minor
                FROM movements GROUP BY account_id
            )
            SELECT a.id, a.currency_code, a.currency_fraction_digits, a.balance_minor,
                COALESCE(t.journal_minor, 0) AS journal_minor
            FROM selected_accounts a LEFT JOIN totals t ON t.account_id = a.id
            ORDER BY a.id
            """;
    private static final String ALL_ACCOUNTS = QUERY.formatted("", "", "", "");
    private static final String ONE_ACCOUNT = QUERY.formatted(
            "WHERE normalized_name = ?",
            "JOIN selected_accounts a ON a.id = t.account_id",
            "JOIN selected_accounts a ON a.id = t.source_account_id",
            "JOIN selected_accounts a ON a.id = t.destination_account_id");

    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlAccountReconciliation(DataSource source) {
        this.source = source;
    }

    @Override
    public List<Balance> reconcile(String accountKey) {
        var balances = new ArrayList<Balance>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(accountKey == null ? ALL_ACCOUNTS : ONE_ACCOUNT)) {
            if (accountKey != null) {
                statement.setString(1, accountKey);
            }
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    var currency =
                            Currency.getInstance(rows.getString("currency_code").strip());
                    int scale = rows.getInt("currency_fraction_digits");
                    balances.add(new Balance(
                            new AccountId(rows.getObject("id", UUID.class)),
                            codec.decode(rows.getLong("balance_minor"), currency, scale),
                            codec.decodeAggregate(rows.getBigDecimal("journal_minor"), currency, scale)));
                }
            }
            return List.copyOf(balances);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }
}
