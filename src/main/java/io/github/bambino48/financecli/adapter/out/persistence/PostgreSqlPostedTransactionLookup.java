package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.out.PostedTransactionLookup;
import io.github.bambino48.financecli.domain.model.TransactionId;
import java.sql.SQLException;
import java.util.Objects;
import javax.sql.DataSource;

public final class PostgreSqlPostedTransactionLookup implements PostedTransactionLookup {
    private static final String FIND = "SELECT 1 FROM external_transactions WHERE id = ?";
    private final DataSource source;

    public PostgreSqlPostedTransactionLookup(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    @Override
    public boolean exists(TransactionId id) {
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(FIND)) {
            statement.setObject(1, id.value());
            try (var row = statement.executeQuery()) {
                return row.next();
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }
}
