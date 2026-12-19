package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.out.CategoryRepository;
import io.github.bambino48.financecli.application.port.out.RepositoryCreateResult;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/** PostgreSQL category persistence backed by the V001 schema. */
public final class PostgreSqlCategoryRepository implements CategoryRepository {
    private static final String INSERT = """
            INSERT INTO categories (id, display_name, normalized_name, category_type)
            VALUES (?, ?, ?, ?)
            """;
    private static final String SELECT_BY_ID = """
            SELECT display_name, category_type
            FROM categories
            WHERE id = ?
            """;

    private static final String SELECT_ID_BY_NAME_AND_TYPE = """
            SELECT id FROM categories WHERE normalized_name = ? AND category_type = ?
            """;
    private final DataSource dataSource;

    public PostgreSqlCategoryRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource must not be null");
    }

    @Override
    public Optional<Category> findById(CategoryId id) {
        Objects.requireNonNull(id, "id must not be null");
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID)) {
            statement.setObject(1, id.value());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                Category category = new Category(
                        id,
                        new CategoryName(result.getString("display_name")),
                        CategoryType.valueOf(result.getString("category_type")));
                return Optional.of(category);
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    public Optional<CategoryId> findIdByNameAndType(CategoryName name, CategoryType type) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(SELECT_ID_BY_NAME_AND_TYPE)) {
            statement.setString(1, name.normalizedKey());
            statement.setString(2, type.name());
            try (ResultSet result = statement.executeQuery()) {
                return result.next()
                        ? Optional.of(new CategoryId(result.getObject("id", UUID.class)))
                        : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    @Override
    public RepositoryCreateResult addIfNameAvailable(Category category) {
        Objects.requireNonNull(category, "category must not be null");
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(INSERT)) {
            statement.setObject(1, category.id().value());
            statement.setString(2, category.name().value());
            statement.setString(3, category.name().normalizedKey());
            statement.setString(4, category.type().name());
            statement.executeUpdate();
            return RepositoryCreateResult.CREATED;
        } catch (SQLException exception) {
            return PostgreSqlExceptionTranslator.creationFailure(
                    exception, "categories_pkey", "categories_type_name_unique");
        }
    }
}
