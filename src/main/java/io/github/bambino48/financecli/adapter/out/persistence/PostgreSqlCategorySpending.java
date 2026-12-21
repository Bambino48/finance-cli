package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.CategorySpending;
import io.github.bambino48.financecli.application.port.in.ReadCategorySpendingUseCase;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;

public final class PostgreSqlCategorySpending implements ReadCategorySpendingUseCase {
    private static final String SUMMARY = """
            SELECT c.display_name, t.currency_code, t.currency_fraction_digits,
                   SUM(t.amount_minor) AS total_minor
            FROM effective_external_transactions t
            JOIN categories c ON c.id = t.category_id
            WHERE t.transaction_kind = 'EXPENSE' AND t.occurred_on BETWEEN ? AND ?
            GROUP BY c.id, c.display_name, t.currency_code, t.currency_fraction_digits
            ORDER BY t.currency_code, total_minor DESC, c.display_name, c.id
            """;

    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlCategorySpending(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    @Override
    public List<CategorySpending> read(CashFlowQuery period) {
        var totals = new ArrayList<CategorySpending>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(SUMMARY)) {
            statement.setObject(1, period.from());
            statement.setObject(2, period.to());
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    var currency =
                            Currency.getInstance(rows.getString("currency_code").strip());
                    var amount = codec.decodeAggregate(
                            rows.getBigDecimal("total_minor"), currency, rows.getInt("currency_fraction_digits"));
                    totals.add(new CategorySpending(rows.getString("display_name"), amount));
                }
            }
            return List.copyOf(totals);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }
}
