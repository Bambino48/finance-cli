package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.SavingsContribution;
import io.github.bambino48.financecli.domain.model.SavingsGoal;
import io.github.bambino48.financecli.domain.model.SavingsGoalId;
import io.github.bambino48.financecli.domain.model.SavingsProgress;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

public final class PostgreSqlSavingsRepository {
    private static final String INSERT_GOAL = """
            INSERT INTO savings_goals (id, display_name, target_minor, currency_code, currency_fraction_digits)
            VALUES (?, ?, ?, ?, ?)
            """;
    private static final String INSERT_CONTRIBUTION = """
            INSERT INTO savings_contributions
                (id, goal_id, amount_minor, currency_code, currency_fraction_digits, occurred_on)
            VALUES (?, ?, ?, ?, ?, ?)
            """;
    private static final String PROGRESS = """
            SELECT goal.*, COALESCE(spending.collected_minor, 0) AS collected_minor
            FROM (SELECT * FROM savings_goals ORDER BY id LIMIT ? OFFSET ?) goal
            LEFT JOIN LATERAL (
                SELECT SUM(amount_minor) AS collected_minor
                FROM savings_contributions WHERE goal_id = goal.id
            ) spending ON TRUE
            ORDER BY goal.id
            """;
    private static final String HISTORY = """
            SELECT id, amount_minor, currency_code, currency_fraction_digits, occurred_on
            FROM savings_contributions WHERE goal_id = ?
            ORDER BY occurred_on DESC, id LIMIT ? OFFSET ?
            """;
    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlSavingsRepository(DataSource source) {
        this.source = source;
    }

    public void addGoal(SavingsGoal goal) {
        var target = goal.target();
        long minor = codec.encode(target);
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(INSERT_GOAL)) {
            statement.setObject(1, goal.id().value());
            statement.setString(2, goal.name());
            statement.setLong(3, minor);
            statement.setString(4, target.currency().getCurrencyCode());
            statement.setInt(5, target.currency().getDefaultFractionDigits());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    public Optional<SavingsGoal> findGoal(SavingsGoalId id) {
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement("SELECT * FROM savings_goals WHERE id = ?")) {
            statement.setObject(1, id.value());
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readGoal(rows)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    public void addContribution(SavingsContribution contribution) {
        var amount = contribution.amount();
        long minor = codec.encode(amount);
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(INSERT_CONTRIBUTION)) {
            statement.setObject(1, contribution.id());
            statement.setObject(2, contribution.goalId().value());
            statement.setLong(3, minor);
            statement.setString(4, amount.currency().getCurrencyCode());
            statement.setInt(5, amount.currency().getDefaultFractionDigits());
            statement.setObject(6, contribution.occurredOn());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    public List<SavingsProgress> progress(int offset, int limit) {
        var result = new ArrayList<SavingsProgress>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(PROGRESS)) {
            statement.setInt(1, limit);
            statement.setInt(2, offset);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    var goal = readGoal(rows);
                    var collected = codec.decodeAggregate(
                            rows.getBigDecimal("collected_minor"),
                            goal.target().currency(),
                            rows.getInt("currency_fraction_digits"));
                    result.add(new SavingsProgress(goal, collected));
                }
            }
            return List.copyOf(result);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    public List<SavingsContribution> contributions(SavingsGoalId id, int offset, int limit) {
        var result = new ArrayList<SavingsContribution>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(HISTORY)) {
            statement.setObject(1, id.value());
            statement.setInt(2, limit);
            statement.setInt(3, offset);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(new SavingsContribution(
                            rows.getObject("id", UUID.class),
                            id,
                            codec.decode(
                                    rows.getLong("amount_minor"),
                                    currency(rows),
                                    rows.getInt("currency_fraction_digits")),
                            rows.getObject("occurred_on", LocalDate.class)));
                }
            }
            return List.copyOf(result);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private SavingsGoal readGoal(ResultSet row) throws SQLException {
        return new SavingsGoal(
                new SavingsGoalId(row.getObject("id", UUID.class)),
                row.getString("display_name"),
                codec.decode(row.getLong("target_minor"), currency(row), row.getInt("currency_fraction_digits")));
    }

    private static Currency currency(ResultSet row) throws SQLException {
        return Currency.getInstance(row.getString("currency_code").strip());
    }
}
