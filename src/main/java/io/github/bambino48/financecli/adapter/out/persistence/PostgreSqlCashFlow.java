package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.CashFlowTotals;
import io.github.bambino48.financecli.application.port.in.ReadCashFlowUseCase;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;

/** Aggregates immutable external postings without including internal transfers. */
public final class PostgreSqlCashFlow implements ReadCashFlowUseCase {
    private static final String SUMMARY = """
            SELECT currency_code, currency_fraction_digits,
                   COALESCE(SUM(amount_minor) FILTER (WHERE transaction_kind = 'INCOME'), 0) AS income_minor,
                   COALESCE(SUM(amount_minor) FILTER (WHERE transaction_kind = 'EXPENSE'), 0) AS expense_minor
            FROM external_transactions
            WHERE occurred_on BETWEEN ? AND ?
            GROUP BY currency_code, currency_fraction_digits
            ORDER BY currency_code, currency_fraction_digits
            """;

    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlCashFlow(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    @Override
    public List<CashFlowTotals> read(CashFlowQuery query) {
        var totals = new ArrayList<CashFlowTotals>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(SUMMARY)) {
            statement.setObject(1, query.from());
            statement.setObject(2, query.to());
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    Currency currency =
                            Currency.getInstance(rows.getString("currency_code").strip());
                    int scale = rows.getInt("currency_fraction_digits");
                    totals.add(new CashFlowTotals(
                            codec.decodeAggregate(rows.getBigDecimal("income_minor"), currency, scale),
                            codec.decodeAggregate(rows.getBigDecimal("expense_minor"), currency, scale)));
                }
            }
            return List.copyOf(totals);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }
}
