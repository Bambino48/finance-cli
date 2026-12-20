package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.Budget;
import io.github.bambino48.financecli.domain.model.BudgetId;
import io.github.bambino48.financecli.domain.model.BudgetPeriod;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.sql.DataSource;

public final class PostgreSqlBudgetRepository {
    private static final String INSERT = """
            INSERT INTO budgets
                (id, category_id, limit_minor, currency_code, currency_fraction_digits, starts_on, ends_on)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT ON CONSTRAINT budgets_category_currency_period_unique DO NOTHING
            """;

    private static final String LIST = """
            SELECT b.*, c.display_name
            FROM budgets b JOIN categories c ON c.id = b.category_id
            ORDER BY b.starts_on DESC, b.ends_on DESC, b.id
            LIMIT ? OFFSET ?
            """;

    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlBudgetRepository(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    public boolean add(Budget budget) {
        var limit = budget.spendingLimit();
        long minor = codec.encode(limit);
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(INSERT)) {
            statement.setObject(1, budget.id().value());
            statement.setObject(2, budget.category().id().value());
            statement.setLong(3, minor);
            statement.setString(4, limit.currency().getCurrencyCode());
            statement.setInt(5, limit.currency().getDefaultFractionDigits());
            statement.setObject(6, budget.period().startInclusive());
            statement.setObject(7, budget.period().endInclusive());
            return statement.executeUpdate() == 1;
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    public List<Budget> list(int offset, int limit) {
        var budgets = new ArrayList<Budget>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(LIST)) {
            statement.setInt(1, limit);
            statement.setInt(2, offset);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    budgets.add(readBudget(rows));
                }
            }
            return List.copyOf(budgets);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private Budget readBudget(ResultSet rows) throws SQLException {
        var currency = Currency.getInstance(rows.getString("currency_code").strip());
        return new Budget(
                new BudgetId(rows.getObject("id", UUID.class)),
                new Category(
                        new CategoryId(rows.getObject("category_id", UUID.class)),
                        new CategoryName(rows.getString("display_name")),
                        CategoryType.EXPENSE),
                codec.decode(rows.getLong("limit_minor"), currency, rows.getInt("currency_fraction_digits")),
                new BudgetPeriod(
                        rows.getObject("starts_on", LocalDate.class), rows.getObject("ends_on", LocalDate.class)));
    }
}
