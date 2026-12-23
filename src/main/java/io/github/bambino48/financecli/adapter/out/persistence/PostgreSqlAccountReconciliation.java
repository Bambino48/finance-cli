package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.Money;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

/** Compares account balances and the full journal projection within one database snapshot. */
public final class PostgreSqlAccountReconciliation {
    private static final String QUERY = """
            WITH journal AS (%s), asset_movements AS (
                SELECT line.account_id,
                    SUM(CASE WHEN journal.reverses_id IS NULL THEN line.amount ELSE -line.amount END) AS total_minor
                FROM journal CROSS JOIN LATERAL (VALUES
                    (journal.account_id, CASE WHEN journal.transaction_kind = 'INCOME'
                        THEN journal.amount_minor::numeric ELSE -journal.amount_minor::numeric END),
                    (CASE WHEN journal.origin = 'TRANSFER' THEN journal.counterpart_id END,
                        journal.credited_amount_minor::numeric)
                ) AS line(account_id, amount)
                WHERE line.account_id IS NOT NULL
                GROUP BY line.account_id
            )
            SELECT a.id, a.currency_code, a.currency_fraction_digits, a.balance_minor,
                COALESCE(m.total_minor, 0) AS journal_minor
            FROM accounts a LEFT JOIN asset_movements m ON m.account_id = a.id
            WHERE (?::text IS NULL OR a.normalized_name = ?)
            ORDER BY a.id
            """.formatted(PostgreSqlOperationsJournal.OPERATIONS);

    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlAccountReconciliation(DataSource source) {
        this.source = source;
    }

    /** A null account key checks every account. */
    public List<Balance> reconcile(String accountKey) {
        var balances = new ArrayList<Balance>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(QUERY)) {
            statement.setString(1, accountKey);
            statement.setString(2, accountKey);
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

    public record Balance(AccountId account, Money stored, Money journal) {
        public Money difference() {
            return stored.subtract(journal);
        }
    }
}
