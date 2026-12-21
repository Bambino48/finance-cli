package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

/** Matches each statement record against active history in one database snapshot. */
public final class PostgreSqlTransactionMatching {
    private static final String PARAMETERS = "(?::bigint, ?::text, ?::text, ?::numeric, ?::text, ?::date, ?::text)";
    private static final String MATCH = """
            WITH statement_rows (record_no, kind, category_key, minor, currency, financial_date, description) AS
                (VALUES %s),
            requests AS (
                SELECT *, count(*) OVER (
                    PARTITION BY kind, category_key, minor, currency, financial_date, description
                ) AS repetitions
                FROM statement_rows
            )
            SELECT record_no, repetitions, candidates.ids[1] AS candidate, cardinality(candidates.ids) AS matches
            FROM requests r
            CROSS JOIN LATERAL (
                SELECT ARRAY(
                    SELECT t.id FROM effective_external_transactions t
                    JOIN categories c ON c.id = t.category_id
                    WHERE t.account_id = ? AND t.occurred_on = r.financial_date
                        AND t.currency_code = r.currency AND t.amount_minor = r.minor
                        AND t.transaction_kind = r.kind AND c.normalized_name = r.category_key
                        AND COALESCE(t.description, '') = r.description
                    LIMIT 2
                ) AS ids
            ) candidates
            ORDER BY record_no
            """;
    private final DataSource source;

    public PostgreSqlTransactionMatching(DataSource source) {
        this.source = source;
    }

    public List<Match> match(AccountId account, List<Request> requests) {
        if (requests.isEmpty() || requests.size() > 1000) {
            throw new IllegalArgumentException("Expected 1 to 1000 statement records");
        }
        var placeholders = String.join(", ", Collections.nCopies(requests.size(), PARAMETERS));
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(MATCH.formatted(placeholders))) {
            int index = 1;
            for (var request : requests) {
                var currency = request.amount().currency();
                statement.setLong(index++, request.number());
                statement.setString(index++, request.kind().name());
                statement.setString(index++, request.category().normalizedKey());
                var minor = request.amount().amount().movePointRight(currency.getDefaultFractionDigits());
                statement.setBigDecimal(index++, minor);
                statement.setString(index++, currency.getCurrencyCode());
                statement.setObject(index++, request.date());
                statement.setString(index++, request.description().value());
            }
            statement.setObject(index, account.value());
            var matches = new ArrayList<Match>();
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    int candidates = rows.getInt("matches");
                    var status = status(candidates, rows.getLong("repetitions"));
                    var id = status == Status.MATCHED ? rows.getObject("candidate", UUID.class) : null;
                    matches.add(new Match(rows.getLong("record_no"), status, id));
                }
            }
            return List.copyOf(matches);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private static Status status(int candidates, long repetitions) {
        if (candidates == 0) {
            return Status.UNMATCHED;
        }
        return candidates == 1 && repetitions == 1 ? Status.MATCHED : Status.AMBIGUOUS;
    }

    public enum Status {
        MATCHED,
        UNMATCHED,
        AMBIGUOUS
    }

    public record Request(
            long number,
            TransactionKind kind,
            CategoryName category,
            Money amount,
            LocalDate date,
            TransactionDescription description) {}

    public record Match(long record, Status status, UUID transactionId) {}
}
