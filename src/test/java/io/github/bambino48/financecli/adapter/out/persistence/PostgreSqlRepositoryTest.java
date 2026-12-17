package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.out.RepositoryCreateResult;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import io.github.bambino48.financecli.domain.model.Money;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Currency;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.postgresql.util.ServerErrorMessage;

class PostgreSqlRepositoryTest {
    private static final AccountId ACCOUNT_ID = new AccountId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static final CategoryId CATEGORY_ID =
            new CategoryId(UUID.fromString("00000000-0000-0000-0000-000000000011"));

    @Test
    void mapsAccountsAndCategoriesFromJdbcRows() {
        Account account =
                new Account(ACCOUNT_ID, new AccountName("Cash"), Currency.getInstance("XOF"), Money.of("2500", "XOF"));
        Category category = new Category(CATEGORY_ID, new CategoryName("Salary"), CategoryType.INCOME);
        DataSource accountData = stubDataSource(Map.of(
                "display_name",
                "Cash",
                "currency_code",
                "XOF",
                "currency_fraction_digits",
                0,
                "balance_minor",
                2500L,
                "version",
                3L));
        DataSource categoryData = stubDataSource(Map.of(
                "display_name", "Salary",
                "category_type", "INCOME"));

        PostgreSqlAccountRepository accounts = new PostgreSqlAccountRepository(accountData);
        PostgreSqlCategoryRepository categories = new PostgreSqlCategoryRepository(categoryData);

        assertThat(accounts.findById(ACCOUNT_ID)).contains(new VersionedAccount(account, 3));
        assertThat(accounts.addIfNameAvailable(account)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(categories.findById(CATEGORY_ID)).contains(category);
        assertThat(categories.addIfNameAvailable(category)).isEqualTo(RepositoryCreateResult.CREATED);
    }

    @Test
    void returnsEmptyWhenRowsDoNotExist() {
        DataSource empty = stubDataSource(Map.of());

        assertThat(new PostgreSqlAccountRepository(empty).findById(ACCOUNT_ID)).isEmpty();
        assertThat(new PostgreSqlCategoryRepository(empty).findById(CATEGORY_ID))
                .isEmpty();
    }

    @Test
    void translatesNamedUniquenessConstraintsPrecisely() {
        Account account = Account.open(ACCOUNT_ID, new AccountName("Cash"), Currency.getInstance("XOF"));
        Category category = new Category(CATEGORY_ID, new CategoryName("Salary"), CategoryType.INCOME);

        assertThat(new PostgreSqlAccountRepository(failingUpdate("accounts_pkey")).addIfNameAvailable(account))
                .isEqualTo(RepositoryCreateResult.IDENTIFIER_CONFLICT);
        assertThat(new PostgreSqlAccountRepository(failingUpdate("accounts_normalized_name_unique"))
                        .addIfNameAvailable(account))
                .isEqualTo(RepositoryCreateResult.NAME_CONFLICT);
        assertThat(new PostgreSqlCategoryRepository(failingUpdate("categories_pkey")).addIfNameAvailable(category))
                .isEqualTo(RepositoryCreateResult.IDENTIFIER_CONFLICT);
        assertThat(new PostgreSqlCategoryRepository(failingUpdate("categories_type_name_unique"))
                        .addIfNameAvailable(category))
                .isEqualTo(RepositoryCreateResult.NAME_CONFLICT);
    }

    @Test
    void redactsUnexpectedDatabaseFailures() {
        SQLException failure = new SQLException("synthetic detail", "08006");
        DataSource failing = stubDataSource(Map.of(), failure, false);
        Account account = Account.open(ACCOUNT_ID, new AccountName("Cash"), Currency.getInstance("XOF"));

        assertThatExceptionOfType(PersistenceAccessException.class)
                .isThrownBy(() -> new PostgreSqlAccountRepository(failing).addIfNameAvailable(account))
                .withMessage("PostgreSQL persistence operation failed")
                .withCause(failure);
        assertThatExceptionOfType(PersistenceAccessException.class)
                .isThrownBy(() -> new PostgreSqlCategoryRepository(connectionFailure()).findById(CATEGORY_ID))
                .withMessage("PostgreSQL persistence operation failed");
    }

    @Test
    void rejectsUniqueViolationsWithoutTheExpectedPostgreSqlConstraintMetadata() {
        assertThat(PostgreSqlExceptionTranslator.isUniqueConstraint(
                        new SQLException("synthetic conflict", "23505"), "accounts_pkey"))
                .isFalse();
        assertThat(PostgreSqlExceptionTranslator.isUniqueConstraint(
                        new PSQLException("synthetic conflict", PSQLState.UNIQUE_VIOLATION), "accounts_pkey"))
                .isFalse();
    }

    @Test
    void rejectsNullPortsAndArguments() {
        DataSource dataSource = stubDataSource(Map.of());
        PostgreSqlAccountRepository accounts = new PostgreSqlAccountRepository(dataSource);
        PostgreSqlCategoryRepository categories = new PostgreSqlCategoryRepository(dataSource);

        assertThatNullPointerException()
                .isThrownBy(() -> new PostgreSqlAccountRepository(null))
                .withMessage("dataSource must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new PostgreSqlCategoryRepository(null))
                .withMessage("dataSource must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> accounts.findById(null))
                .withMessage("id must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> accounts.addIfNameAvailable(null))
                .withMessage("account must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> categories.findById(null))
                .withMessage("id must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> categories.addIfNameAvailable(null))
                .withMessage("category must not be null");
    }

    private static DataSource failingUpdate(String constraint) {
        String fields = "SERROR\0C23505\0n" + constraint + "\0Msynthetic conflict\0\0";
        return stubDataSource(Map.of(), new PSQLException(new ServerErrorMessage(fields)), false);
    }

    private static DataSource connectionFailure() {
        return stubDataSource(Map.of(), new SQLException("synthetic connection failure", "08006"), true);
    }

    private static DataSource stubDataSource(Map<String, Object> row) {
        return stubDataSource(row, null, false);
    }

    private static DataSource stubDataSource(Map<String, Object> row, SQLException failure, boolean failOnConnection) {
        ResultSet resultSet = proxy(ResultSet.class, new JdbcHandler(row, null, false));
        PreparedStatement statement =
                proxy(PreparedStatement.class, new JdbcHandler(Map.of(), failure, false, resultSet));
        Connection connection = proxy(Connection.class, new JdbcHandler(Map.of(), null, false, statement));
        return proxy(DataSource.class, new JdbcHandler(Map.of(), failure, failOnConnection, connection));
    }

    private static <T> T proxy(Class<T> type, JdbcHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler));
    }
}
