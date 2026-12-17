package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;

class PostgreSqlDriverTest {
    @Test
    void loadsPinnedDriverThroughJdbcServiceProvider() throws SQLException {
        Driver driver = DriverManager.getDriver("jdbc:postgresql://localhost/financecli");

        assertThat(driver.getClass().getName()).isEqualTo("org.postgresql.Driver");
        assertThat(driver.getMajorVersion()).isEqualTo(42);
        assertThat(driver.getMinorVersion()).isEqualTo(7);
        assertThat(driver.acceptsURL("jdbc:postgresql://localhost/financecli")).isTrue();
        assertThat(driver.acceptsURL("jdbc:sqlite:financecli.db")).isFalse();
    }
}
