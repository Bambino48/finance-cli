package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class PostgreSqlMigrationManagerTest {
    @Test
    void rejectsMissingConnectionSettingsBeforeOpeningAConnection() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PostgreSqlMigrationManager(" ", "user", "password"))
                .withMessage("jdbcUrl must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PostgreSqlMigrationManager("jdbc:postgresql://localhost/test", "", "password"))
                .withMessage("username must not be blank");
        assertThatNullPointerException()
                .isThrownBy(() -> new PostgreSqlMigrationManager("jdbc:postgresql://localhost/test", "user", null))
                .withMessage("password must not be null");
    }
}
