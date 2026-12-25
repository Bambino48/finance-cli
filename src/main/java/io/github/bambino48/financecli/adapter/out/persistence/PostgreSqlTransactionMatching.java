package io.github.bambino48.financecli.adapter.out.persistence;

import com.fasterxml.jackson.core.JsonFactory;
import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

/** Matches each statement record against active history in one database snapshot. */
public final class PostgreSqlTransactionMatching {
    private static final JsonFactory JSON = new JsonFactory();
    private static final String MATCH = """
            WITH statement_rows AS (
                SELECT * FROM jsonb_to_recordset(?::jsonb) AS row_data (
                    record_no bigint, kind text, category_key text, minor numeric,
                    currency text, financial_date date, description text
                )
            ),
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
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(MATCH)) {
            statement.setString(1, encodeRows(requests));
            statement.setObject(2, account.value());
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

    private static String encodeRows(List<Request> requests) {
        var payload = new StringWriter();
        try (var json = JSON.createGenerator(payload)) {
            json.writeStartArray();
            for (var request : requests) {
                var currency = request.amount().currency();
                var minor = request.amount().amount().movePointRight(currency.getDefaultFractionDigits());
                json.writeStartObject();
                json.writeNumberField("record_no", request.number());
                json.writeStringField("kind", request.kind().name());
                json.writeStringField("category_key", request.category().normalizedKey());
                json.writeNumberField("minor", minor);
                json.writeStringField("currency", currency.getCurrencyCode());
                json.writeStringField("financial_date", request.date().toString());
                json.writeStringField("description", request.description().value());
                json.writeEndObject();
            }
            json.writeEndArray();
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not encode statement rows", exception);
        }
        return payload.toString();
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
