package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.out.BudgetSpendingRepository;
import io.github.bambino48.financecli.domain.model.BudgetPeriod;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.Money;
import java.sql.SQLException;
import java.util.Currency;
import java.util.Objects;
import javax.sql.DataSource;

/** Aggregates posted expense history without reading transaction rows into the application. */
public final class PostgreSqlBudgetSpendingRepository implements BudgetSpendingRepository {
    private static final String SUM_EXPENSES = """
            SELECT COALESCE(SUM(amount_minor), 0) AS total_minor
            FROM effective_external_transactions
            WHERE category_id = ? AND transaction_kind = 'EXPENSE'
              AND occurred_on BETWEEN ? AND ?
              AND currency_code = ? AND currency_fraction_digits = ?
            """;

    private final DataSource source;

    public PostgreSqlBudgetSpendingRepository(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    @Override
    public Money sumExpenses(CategoryId categoryId, BudgetPeriod period, Currency currency) {
        int scale = currency.getDefaultFractionDigits();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(SUM_EXPENSES)) {
            statement.setObject(1, categoryId.value());
            statement.setObject(2, period.startInclusive());
            statement.setObject(3, period.endInclusive());
            statement.setString(4, currency.getCurrencyCode());
            statement.setInt(5, scale);
            try (var row = statement.executeQuery()) {
                if (!row.next()) {
                    throw new SQLException("Missing expense aggregate");
                }
                return new Money(row.getBigDecimal("total_minor").movePointLeft(scale), currency);
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }
}
