package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PostgreSqlIntegrationIT {
    private static final String JDBC_URL = requiredEnvironment("FINANCECLI_IT_JDBC_URL");
    private static final String USERNAME = requiredEnvironment("FINANCECLI_IT_USERNAME");
    private static final String PASSWORD = requiredEnvironment("FINANCECLI_IT_PASSWORD");

    @Test
    void connectsWithARestrictedRoleAndDedicatedSchema() throws SQLException {
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT current_user, current_schema(), rolsuper, rolcreatedb, rolcreaterole "
                                + "FROM pg_roles WHERE rolname = current_user");
                ResultSet result = statement.executeQuery()) {
            assertThat(result.next()).isTrue();
            assertThat(result.getString("current_user")).isEqualTo(USERNAME);
            assertThat(result.getString("current_schema")).isEqualTo("financecli");
            assertThat(result.getBoolean("rolsuper")).isFalse();
            assertThat(result.getBoolean("rolcreatedb")).isFalse();
            assertThat(result.getBoolean("rolcreaterole")).isFalse();
        }
    }

    @Test
    void roundTripsSignedBigintBoundaries() throws SQLException {
        try (Connection connection = openConnection();
                Statement schema = connection.createStatement()) {
            schema.execute("CREATE TEMP TABLE money_probe (id UUID PRIMARY KEY, amount_minor BIGINT NOT NULL)");
            try (PreparedStatement insert =
                            connection.prepareStatement("INSERT INTO money_probe (id, amount_minor) VALUES (?, ?)");
                    PreparedStatement select =
                            connection.prepareStatement("SELECT amount_minor FROM money_probe ORDER BY amount_minor")) {
                insert.setObject(1, UUID.fromString("00000000-0000-0000-0000-000000000001"));
                insert.setLong(2, Long.MIN_VALUE);
                insert.addBatch();
                insert.setObject(1, UUID.fromString("00000000-0000-0000-0000-000000000002"));
                insert.setLong(2, Long.MAX_VALUE);
                insert.addBatch();
                assertThat(insert.executeBatch()).containsExactly(1, 1);

                try (ResultSet result = select.executeQuery()) {
                    assertThat(result.next()).isTrue();
                    assertThat(result.getLong(1)).isEqualTo(Long.MIN_VALUE);
                    assertThat(result.next()).isTrue();
                    assertThat(result.getLong(1)).isEqualTo(Long.MAX_VALUE);
                    assertThat(result.next()).isFalse();
                }
            }
        }
    }

    @Test
    void rollsBackAnIncompleteWriteSet() throws SQLException {
        try (Connection connection = openConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE TEMP TABLE rollback_probe (value INTEGER NOT NULL)");
            connection.setAutoCommit(false);
            statement.executeUpdate("INSERT INTO rollback_probe (value) VALUES (1)");
            connection.rollback();

            try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM rollback_probe")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getLong(1)).isZero();
            }
        }
    }

    @Test
    void enforcesBoundedRowLockWaiting() throws SQLException {
        try (Connection setup = openConnection();
                Statement statement = setup.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS lock_probe");
            statement.execute("CREATE TABLE lock_probe (id UUID PRIMARY KEY, version BIGINT NOT NULL)");
            statement.execute("INSERT INTO lock_probe VALUES ('00000000-0000-0000-0000-000000000001', 0)");
        }

        try (Connection holder = openConnection();
                Connection contender = openConnection()) {
            holder.setAutoCommit(false);
            contender.setAutoCommit(false);
            try (Statement holderStatement = holder.createStatement();
                    Statement contenderStatement = contender.createStatement()) {
                holderStatement
                        .executeQuery("SELECT version FROM lock_probe FOR UPDATE")
                        .close();
                contenderStatement.execute("SET LOCAL lock_timeout = '250ms'");

                assertThatExceptionOfType(SQLException.class)
                        .isThrownBy(() -> contenderStatement.executeQuery("SELECT version FROM lock_probe FOR UPDATE"))
                        .extracting(SQLException::getSQLState)
                        .isEqualTo("55P03");
            } finally {
                contender.rollback();
                holder.rollback();
            }
        } finally {
            try (Connection cleanup = openConnection();
                    Statement statement = cleanup.createStatement()) {
                statement.execute("DROP TABLE IF EXISTS lock_probe");
            }
        }
    }

    private static Connection openConnection() throws SQLException {
        return DriverManager.getConnection(JDBC_URL, USERNAME, PASSWORD);
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required integration-test environment variable: " + name);
        }
        return value;
    }
}
