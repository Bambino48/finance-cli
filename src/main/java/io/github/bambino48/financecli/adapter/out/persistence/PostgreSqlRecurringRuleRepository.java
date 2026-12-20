package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.RecurrenceFrequency;
import io.github.bambino48.financecli.domain.model.RecurringTransaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

public final class PostgreSqlRecurringRuleRepository {
    private static final String INSERT = """
            INSERT INTO recurring_rules (id, account_id, category_id, transaction_kind, amount_minor,
                currency_code, currency_fraction_digits, first_occurrence_on, frequency, description)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SELECT = """
            SELECT rule.*, category.display_name
            FROM recurring_rules rule JOIN categories category ON category.id = rule.category_id
            """;

    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlRecurringRuleRepository(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    public void add(RecurringTransaction rule) {
        var currency = rule.amount().currency();
        long minorUnits = codec.encode(rule.amount());
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(INSERT)) {
            statement.setObject(1, rule.id());
            statement.setObject(2, rule.accountId().value());
            statement.setObject(3, rule.category().id().value());
            statement.setString(4, rule.kind().name());
            statement.setLong(5, minorUnits);
            statement.setString(6, currency.getCurrencyCode());
            statement.setInt(7, currency.getDefaultFractionDigits());
            statement.setObject(8, rule.firstOccurrenceOn());
            statement.setString(9, rule.frequency().name());
            statement.setString(
                    10, rule.description().isEmpty() ? null : rule.description().value());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    public Optional<RecurringTransaction> find(UUID id) {
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(SELECT + "WHERE rule.id = ?")) {
            statement.setObject(1, id);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readRule(rows)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    public List<RecurringTransaction> list(int offset, int limit) {
        var rules = new ArrayList<RecurringTransaction>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(SELECT + "ORDER BY rule.id LIMIT ? OFFSET ?")) {
            statement.setInt(1, limit);
            statement.setInt(2, offset);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    rules.add(readRule(rows));
                }
            }
            return List.copyOf(rules);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private RecurringTransaction readRule(ResultSet row) throws SQLException {
        var kind = TransactionKind.valueOf(row.getString("transaction_kind"));
        var currency = Currency.getInstance(row.getString("currency_code").strip());
        var category = new Category(
                new CategoryId(row.getObject("category_id", UUID.class)),
                new CategoryName(row.getString("display_name")),
                kind.requiredCategoryType());
        var description = Optional.ofNullable(row.getString("description")).orElse("");
        return new RecurringTransaction(
                row.getObject("id", UUID.class),
                new AccountId(row.getObject("account_id", UUID.class)),
                category,
                kind,
                codec.decode(row.getLong("amount_minor"), currency, row.getInt("currency_fraction_digits")),
                row.getObject("first_occurrence_on", LocalDate.class),
                RecurrenceFrequency.valueOf(row.getString("frequency")),
                new TransactionDescription(description));
    }
}
