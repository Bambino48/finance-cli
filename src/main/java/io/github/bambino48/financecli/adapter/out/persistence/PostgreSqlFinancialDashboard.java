package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.adapter.out.persistence.exception.StoredCurrencyMetadataException;
import io.github.bambino48.financecli.application.port.in.FinancialDashboard;
import io.github.bambino48.financecli.application.port.in.FinancialDashboard.CurrencyBalance;
import io.github.bambino48.financecli.application.port.in.ReadFinancialDashboardUseCase;
import io.github.bambino48.financecli.domain.model.Money;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.Objects;
import javax.sql.DataSource;

/** Builds the dashboard with a single PostgreSQL aggregate query. */
public final class PostgreSqlFinancialDashboard implements ReadFinancialDashboardUseCase {
    private static final String SUMMARY = """
            SELECT currency_code, currency_fraction_digits, COUNT(*) AS account_count,
                   SUM(balance_minor) AS total_minor
            FROM accounts
            GROUP BY currency_code, currency_fraction_digits
            ORDER BY currency_code, currency_fraction_digits
            """;
    private final DataSource source;

    public PostgreSqlFinancialDashboard(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    @Override
    public FinancialDashboard read() {
        var balances = new ArrayList<CurrencyBalance>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(SUMMARY);
                var rows = statement.executeQuery()) {
            while (rows.next()) {
                Currency currency =
                        Currency.getInstance(rows.getString("currency_code").strip());
                int scale = rows.getInt("currency_fraction_digits");
                int expected = currency.getDefaultFractionDigits();
                if (scale != expected) {
                    throw new StoredCurrencyMetadataException(currency, scale, expected);
                }
                Money total = new Money(rows.getBigDecimal("total_minor").movePointLeft(scale), currency);
                balances.add(new CurrencyBalance(total, rows.getLong("account_count")));
            }
            return new FinancialDashboard(balances);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }
}
