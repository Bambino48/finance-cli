package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.in.CashFlowComparison;
import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.CashFlowTotals;
import io.github.bambino48.financecli.application.port.in.CompareCashFlowUseCase;
import io.github.bambino48.financecli.application.port.in.ReadCashFlowUseCase;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;

/** Aggregates immutable external postings without including internal transfers. */
public final class PostgreSqlCashFlow implements ReadCashFlowUseCase, CompareCashFlowUseCase {
    private static final String SUMMARY = """
            SELECT currency_code, currency_fraction_digits,
                   COALESCE(SUM(amount_minor) FILTER (WHERE transaction_kind = 'INCOME'), 0) AS income_minor,
                   COALESCE(SUM(amount_minor) FILTER (WHERE transaction_kind = 'EXPENSE'), 0) AS expense_minor
            FROM effective_external_transactions
            WHERE occurred_on BETWEEN ? AND ?
            GROUP BY currency_code, currency_fraction_digits
            """;
    private static final String COMPARISON = """
            WITH baseline AS (%s), comparison AS (%s)
            SELECT currency_code, currency_fraction_digits,
                   COALESCE(baseline.income_minor, 0) AS baseline_income_minor,
                   COALESCE(baseline.expense_minor, 0) AS baseline_expense_minor,
                   COALESCE(comparison.income_minor, 0) AS comparison_income_minor,
                   COALESCE(comparison.expense_minor, 0) AS comparison_expense_minor
            FROM baseline FULL JOIN comparison USING (currency_code, currency_fraction_digits)
            ORDER BY currency_code, currency_fraction_digits
            """.formatted(SUMMARY, SUMMARY);

    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlCashFlow(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    @Override
    public List<CashFlowTotals> read(CashFlowQuery query) {
        var totals = new ArrayList<CashFlowTotals>();
        try (var connection = source.getConnection();
                var statement =
                        connection.prepareStatement(SUMMARY + "ORDER BY currency_code, currency_fraction_digits")) {
            bindPeriod(statement, 1, query);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    totals.add(readTotals(rows, ""));
                }
            }
            return List.copyOf(totals);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    @Override
    public List<CashFlowComparison> compare(CashFlowQuery baseline, CashFlowQuery comparison) {
        var totals = new ArrayList<CashFlowComparison>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(COMPARISON)) {
            bindPeriod(statement, 1, baseline);
            bindPeriod(statement, 3, comparison);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    totals.add(new CashFlowComparison(readTotals(rows, "baseline_"), readTotals(rows, "comparison_")));
                }
            }
            return List.copyOf(totals);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private static void bindPeriod(PreparedStatement statement, int first, CashFlowQuery period) throws SQLException {
        statement.setObject(first, period.from());
        statement.setObject(first + 1, period.to());
    }

    private CashFlowTotals readTotals(ResultSet rows, String prefix) throws SQLException {
        Currency currency = Currency.getInstance(rows.getString("currency_code").strip());
        int scale = rows.getInt("currency_fraction_digits");
        return new CashFlowTotals(
                codec.decodeAggregate(rows.getBigDecimal(prefix + "income_minor"), currency, scale),
                codec.decodeAggregate(rows.getBigDecimal(prefix + "expense_minor"), currency, scale));
    }
}
