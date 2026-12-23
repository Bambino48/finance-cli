package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.TransactionEntryKind;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import io.github.bambino48.financecli.application.port.out.TransactionQueryRepository;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/** PostgreSQL read adapter for unified external and transfer history. */
public final class PostgreSqlTransactionQueryRepository implements TransactionQueryRepository {
    private static final String SEARCH = """
            WITH criteria AS (
                SELECT ?::uuid AS account_id, ?::date AS from_date, ?::date AS to_date,
                       ?::uuid AS category_id, ?::text AS entry_kind,
                       ?::numeric AS min_amount, ?::numeric AS max_amount
            ), history AS (
                SELECT transaction.id, transaction.account_id, transaction.amount_minor,
                       transaction.currency_code, transaction.currency_fraction_digits,
                       transaction.transaction_kind AS entry_kind, transaction.category_id,
                       transaction.occurred_on, transaction.recorded_at, transaction.description
                FROM external_transactions transaction, criteria
                WHERE transaction.account_id = criteria.account_id
                UNION ALL
                SELECT transfer.id, transfer.source_account_id, transfer.amount_minor,
                       transfer.currency_code, transfer.currency_fraction_digits,
                       'TRANSFER_OUT', NULL::uuid, transfer.occurred_on,
                       transfer.recorded_at, transfer.description
                FROM transfers transfer, criteria
                WHERE transfer.source_account_id = criteria.account_id
                UNION ALL
                SELECT transfer.id, transfer.destination_account_id, transfer.credited_amount_minor,
                       transfer.credited_currency_code, transfer.credited_fraction_digits,
                       'TRANSFER_IN', NULL::uuid, transfer.occurred_on,
                       transfer.recorded_at, transfer.description
                FROM transfers transfer, criteria
                WHERE transfer.destination_account_id = criteria.account_id
            )
            SELECT history.*
            FROM history, criteria
            WHERE (criteria.from_date IS NULL OR history.occurred_on >= criteria.from_date)
              AND (criteria.to_date IS NULL OR history.occurred_on <= criteria.to_date)
              AND (criteria.category_id IS NULL OR history.category_id = criteria.category_id)
              AND (criteria.entry_kind IS NULL OR history.entry_kind = criteria.entry_kind)
              AND (criteria.min_amount IS NULL
                   OR history.amount_minor >=
                       criteria.min_amount * power(10::numeric, history.currency_fraction_digits))
              AND (criteria.max_amount IS NULL
                   OR history.amount_minor <=
                       criteria.max_amount * power(10::numeric, history.currency_fraction_digits))
            ORDER BY %s, history.id, history.entry_kind
            LIMIT ? OFFSET ?
            """;

    private final DataSource dataSource;
    private final MinorUnitMoneyCodec moneyCodec;

    public PostgreSqlTransactionQueryRepository(DataSource dataSource) {
        this(dataSource, new MinorUnitMoneyCodec());
    }

    PostgreSqlTransactionQueryRepository(DataSource dataSource, MinorUnitMoneyCodec moneyCodec) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource must not be null");
        this.moneyCodec = Objects.requireNonNull(moneyCodec, "moneyCodec must not be null");
    }

    @Override
    public List<TransactionView> searchTransactions(SearchTransactionsQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        return readTransactions(query, query.limit());
    }

    /** Reads a bounded export in one statement, including one row to detect overflow. */
    public List<TransactionView> readForExport(SearchTransactionsQuery query, int maximumRows) {
        Objects.requireNonNull(query, "query must not be null");
        return readTransactions(query, Math.addExact(maximumRows, 1));
    }

    private List<TransactionView> readTransactions(SearchTransactionsQuery query, int limit) {
        String order = switch (query.sort()) {
            case DATE_DESC -> "history.occurred_on DESC, history.recorded_at DESC";
            case DATE_ASC -> "history.occurred_on ASC, history.recorded_at ASC";
            case AMOUNT_DESC -> "history.amount_minor DESC, history.occurred_on DESC, history.recorded_at DESC";
            case AMOUNT_ASC -> "history.amount_minor ASC, history.occurred_on DESC, history.recorded_at DESC";
        };
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(SEARCH.formatted(order))) {
            statement.setObject(1, query.accountId().value());
            statement.setObject(2, query.from().orElse(null));
            statement.setObject(3, query.to().orElse(null));
            statement.setObject(4, query.categoryId().map(CategoryId::value).orElse(null));
            statement.setString(5, query.kind().map(Enum::name).orElse(null));
            statement.setBigDecimal(6, query.minAmount().orElse(null));
            statement.setBigDecimal(7, query.maxAmount().orElse(null));
            statement.setInt(8, limit);
            statement.setInt(9, query.offset());
            try (ResultSet result = statement.executeQuery()) {
                List<TransactionView> history = new ArrayList<>();
                while (result.next()) {
                    history.add(mapEntry(result));
                }
                return List.copyOf(history);
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private TransactionView mapEntry(ResultSet result) throws SQLException {
        Currency currency =
                Currency.getInstance(result.getString("currency_code").strip());
        Money amount =
                moneyCodec.decode(result.getLong("amount_minor"), currency, result.getInt("currency_fraction_digits"));
        UUID categoryId = result.getObject("category_id", UUID.class);
        String description = result.getString("description");
        return new TransactionView(
                result.getObject("id", UUID.class),
                new AccountId(result.getObject("account_id", UUID.class)),
                amount,
                TransactionEntryKind.valueOf(result.getString("entry_kind")),
                Optional.ofNullable(categoryId).map(CategoryId::new),
                result.getObject("occurred_on", java.time.LocalDate.class),
                result.getTimestamp("recorded_at").toInstant(),
                description == null ? TransactionDescription.empty() : new TransactionDescription(description));
    }
}
