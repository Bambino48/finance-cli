package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlOperationsJournal.Origin;
import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.LedgerAccount;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import javax.sql.DataSource;

/** Appends a compensating operation and updates its asset balances in the same transaction. */
public final class PostgreSqlOperationReversal {
    private static final String INSERT = """
            INSERT INTO operation_reversals (id, external_id, transfer_id, recorded_at, reason)
            VALUES (?, ?, ?, CURRENT_TIMESTAMP, ?) ON CONFLICT DO NOTHING
            """;
    private static final String UPDATE_BALANCE = """
            UPDATE accounts SET balance_minor = balance_minor + ?, version = version + 1
            WHERE id = ? AND balance_minor >= ?
            """;

    public enum Result {
        RECORDED,
        NOT_FOUND,
        ALREADY_REVERSED,
        INSUFFICIENT_FUNDS
    }

    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlOperationReversal(DataSource source) {
        this.source = source;
    }

    public Result reverse(Origin origin, UUID originalId, UUID reversalId, TransactionDescription reason) {
        if (reason.isEmpty()) {
            throw new IllegalArgumentException("A reversal requires a reason");
        }
        try (var connection = source.getConnection()) {
            connection.setAutoCommit(false);
            try {
                var result = reverse(connection, origin, originalId, reversalId, reason);
                if (result == Result.RECORDED) {
                    connection.commit();
                } else {
                    connection.rollback();
                }
                return result;
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private Result reverse(
            Connection connection, Origin origin, UUID originalId, UUID reversalId, TransactionDescription reason)
            throws SQLException {
        var operation = new PostgreSqlOperationsJournal(source).findOriginal(connection, origin, originalId);
        if (operation.isEmpty()) {
            return Result.NOT_FOUND;
        }
        try (var insert = connection.prepareStatement(INSERT)) {
            insert.setObject(1, reversalId);
            insert.setObject(2, origin == Origin.EXTERNAL ? originalId : null);
            insert.setObject(3, origin == Origin.TRANSFER ? originalId : null);
            insert.setString(4, reason.value());
            if (insert.executeUpdate() == 0) {
                return Result.ALREADY_REVERSED;
            }
        }
        // Match the transfer coordinator's UUID string order to serialize account updates consistently.
        Map<String, Long> changes = new TreeMap<>();
        for (var line : PostgreSqlOperationsJournal.reverseLines(
                operation.orElseThrow().entry().entries())) {
            if (line.account() instanceof LedgerAccount.Asset asset) {
                changes.put(
                        asset.accountId().value().toString(),
                        codec.encode(line.posting().debitEffect()));
            }
        }
        try (var update = connection.prepareStatement(UPDATE_BALANCE)) {
            for (var change : changes.entrySet()) {
                long delta = change.getValue();
                update.setLong(1, delta);
                update.setObject(2, UUID.fromString(change.getKey()));
                update.setLong(3, Math.max(0, -delta));
                if (update.executeUpdate() != 1) {
                    return Result.INSUFFICIENT_FUNDS;
                }
            }
        }
        return Result.RECORDED;
    }
}
