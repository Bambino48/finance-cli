package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.ExchangeRate;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

/** Reads the original exchange evidence of posted transfers. */
public final class PostgreSqlExchangeRateHistory {
    private static final String LIST = """
            SELECT transfer_id, occurred_on, recorded_at, exchange_rate, rounding_mode, reversal_id
            FROM exchange_rate_history
            WHERE source_currency_code = ?::char(3) AND destination_currency_code = ?::char(3)
                AND occurred_on >= COALESCE(?::date, '-infinity'::date)
                AND occurred_on <= COALESCE(?::date, 'infinity'::date)
            ORDER BY occurred_on DESC, recorded_at DESC, transfer_id DESC
            LIMIT ? OFFSET ?
            """;

    private final DataSource source;

    public PostgreSqlExchangeRateHistory(DataSource source) {
        this.source = source;
    }

    public List<Observation> list(Currency from, Currency to, LocalDate since, LocalDate until, int limit, int offset) {
        var observations = new ArrayList<Observation>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(LIST)) {
            statement.setString(1, from.getCurrencyCode());
            statement.setString(2, to.getCurrencyCode());
            statement.setObject(3, since);
            statement.setObject(4, until);
            statement.setInt(5, limit);
            statement.setInt(6, offset);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    observations.add(new Observation(
                            rows.getObject("transfer_id", UUID.class),
                            rows.getObject("occurred_on", LocalDate.class),
                            rows.getTimestamp("recorded_at").toInstant(),
                            new ExchangeRate(from, to, rows.getBigDecimal("exchange_rate")),
                            RoundingMode.valueOf(rows.getString("rounding_mode")),
                            rows.getObject("reversal_id", UUID.class)));
                }
            }
            return List.copyOf(observations);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    public record Observation(
            UUID transferId,
            LocalDate occurredOn,
            Instant recordedAt,
            ExchangeRate rate,
            RoundingMode rounding,
            UUID reversalId) {}
}
