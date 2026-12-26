package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.exception.DuplicateTransactionException;
import io.github.bambino48.financecli.application.port.out.FinancialUnitOfWork;
import io.github.bambino48.financecli.application.port.out.PersistenceCommitResult;
import io.github.bambino48.financecli.application.port.out.TransactionBatchWriter;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.Transfer;
import io.github.bambino48.financecli.domain.model.TransferResult;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;

/** PostgreSQL transaction coordinator for immutable financial history and versioned balances. */
public final class PostgreSqlFinancialUnitOfWork implements FinancialUnitOfWork, TransactionBatchWriter {
    private static final String LOCK_ACCOUNT = "SELECT version FROM accounts WHERE id = ? FOR UPDATE";
    private static final String FIND_DUPLICATE = """
            SELECT 1 FROM effective_external_transactions
            WHERE account_id = ? AND occurred_on = ? AND category_id = ? AND transaction_kind = ?
                AND amount_minor = ? AND currency_code = ? AND currency_fraction_digits = ?
                AND COALESCE(description, '') = ?
            LIMIT 1
            """;
    private static final String UPDATE_ACCOUNT = """
            UPDATE accounts
            SET balance_minor = ?, version = version + 1
            WHERE id = ? AND version = ?
            """;
    private static final String INSERT_TRANSACTION = """
            INSERT INTO external_transactions
                (id, account_id, category_id, transaction_kind, amount_minor,
                 currency_code, currency_fraction_digits, occurred_on, recorded_at, description)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String INSERT_TRANSFER = """
            INSERT INTO transfers
                (id, source_account_id, destination_account_id, amount_minor,
                 currency_code, currency_fraction_digits, occurred_on, recorded_at, description,
                 destination_amount_minor, destination_currency_code, destination_fraction_digits,
                 exchange_rate, rounding_mode)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final DataSource dataSource;
    private final MinorUnitMoneyCodec moneyCodec;

    public PostgreSqlFinancialUnitOfWork(DataSource dataSource) {
        this(dataSource, new MinorUnitMoneyCodec());
    }

    PostgreSqlFinancialUnitOfWork(DataSource dataSource, MinorUnitMoneyCodec moneyCodec) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource must not be null");
        this.moneyCodec = Objects.requireNonNull(moneyCodec, "moneyCodec must not be null");
    }

    @Override
    public PersistenceCommitResult recordExternalTransaction(
            Transaction transaction, VersionedAccount expectedAccount, Account updatedAccount) {
        Objects.requireNonNull(transaction, "transaction must not be null");
        Objects.requireNonNull(expectedAccount, "expectedAccount must not be null");
        Objects.requireNonNull(updatedAccount, "updatedAccount must not be null");
        requireAccount(transaction.accountId(), expectedAccount, updatedAccount);

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Long currentVersion = lockVersion(connection, transaction.accountId());
                if (currentVersion == null || currentVersion != expectedAccount.version()) {
                    connection.rollback();
                    return PersistenceCommitResult.CONFLICT;
                }
                insertTransaction(connection, transaction);
                if (!updateAccount(connection, updatedAccount, expectedAccount.version())) {
                    connection.rollback();
                    return PersistenceCommitResult.CONFLICT;
                }
                connection.commit();
                return PersistenceCommitResult.COMMITTED;
            } catch (SQLException exception) {
                rollback(connection, exception);
                if (PostgreSqlExceptionTranslator.isUniqueConstraint(exception, "external_transactions_pkey")) {
                    return PersistenceCommitResult.CONFLICT;
                }
                throw new PersistenceAccessException(exception);
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    @Override
    public PersistenceCommitResult recordTransfer(
            TransferResult result, VersionedAccount expectedSource, VersionedAccount expectedDestination) {
        Objects.requireNonNull(result, "transfer must not be null");
        Objects.requireNonNull(expectedSource, "expectedSource must not be null");
        Objects.requireNonNull(expectedDestination, "expectedDestination must not be null");
        Transfer transfer = result.transfer();
        requireTransferAccounts(transfer, result, expectedSource, expectedDestination);

        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                AccountId first =
                        Comparator.comparing((AccountId id) -> id.value().toString())
                                                .compare(transfer.sourceAccountId(), transfer.destinationAccountId())
                                        <= 0
                                ? transfer.sourceAccountId()
                                : transfer.destinationAccountId();
                AccountId second = first.equals(transfer.sourceAccountId())
                        ? transfer.destinationAccountId()
                        : transfer.sourceAccountId();
                Long firstVersion = lockVersion(connection, first);
                Long secondVersion = lockVersion(connection, second);
                if (!versionsMatch(first, firstVersion, secondVersion, expectedSource, expectedDestination)) {
                    connection.rollback();
                    return PersistenceCommitResult.CONFLICT;
                }
                insertTransfer(connection, transfer);
                if (!updateAccount(connection, result.source(), expectedSource.version())
                        || !updateAccount(connection, result.destination(), expectedDestination.version())) {
                    connection.rollback();
                    return PersistenceCommitResult.CONFLICT;
                }
                connection.commit();
                return PersistenceCommitResult.COMMITTED;
            } catch (SQLException exception) {
                rollback(connection, exception);
                if (PostgreSqlExceptionTranslator.isUniqueConstraint(exception, "transfers_pkey")) {
                    return PersistenceCommitResult.CONFLICT;
                }
                throw new PersistenceAccessException(exception);
            } catch (RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    /** Records a validated, ordered batch under a single account lock. */
    @Override
    public PersistenceCommitResult recordExternalBatch(VersionedAccount expected, List<Transaction> transactions) {
        var batch = List.copyOf(transactions);
        if (batch.isEmpty()) {
            throw new IllegalArgumentException("An import batch must contain at least one transaction");
        }
        var account = expected.account();
        for (var transaction : batch) {
            account = account.apply(transaction);
        }
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Long version = lockVersion(connection, account.id());
                if (version == null || version != expected.version()) {
                    connection.rollback();
                    return PersistenceCommitResult.CONFLICT;
                }
                try (var duplicate = connection.prepareStatement(FIND_DUPLICATE)) {
                    for (var transaction : batch) {
                        rejectDuplicate(duplicate, transaction);
                        insertTransaction(connection, transaction);
                    }
                }
                if (!updateAccount(connection, account, expected.version())) {
                    connection.rollback();
                    return PersistenceCommitResult.CONFLICT;
                }
                connection.commit();
                return PersistenceCommitResult.COMMITTED;
            } catch (SQLException exception) {
                rollback(connection, exception);
                if (PostgreSqlExceptionTranslator.isUniqueConstraint(exception, "external_transactions_pkey")) {
                    return PersistenceCommitResult.CONFLICT;
                }
                throw new PersistenceAccessException(exception);
            } catch (RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private Long lockVersion(Connection connection, AccountId id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_ACCOUNT)) {
            statement.setObject(1, id.value());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong("version") : null;
            }
        }
    }

    private void rejectDuplicate(PreparedStatement statement, Transaction transaction) throws SQLException {
        var currency = transaction.amount().currency();
        statement.setObject(1, transaction.accountId().value());
        statement.setObject(2, transaction.occurredOn());
        statement.setObject(3, transaction.categoryId().value());
        statement.setString(4, transaction.kind().name());
        statement.setLong(5, moneyCodec.encode(transaction.amount()));
        statement.setString(6, currency.getCurrencyCode());
        statement.setInt(7, currency.getDefaultFractionDigits());
        statement.setString(8, transaction.description().value());
        try (var rows = statement.executeQuery()) {
            if (rows.next()) {
                throw new DuplicateTransactionException();
            }
        }
    }

    private boolean updateAccount(Connection connection, Account account, long expectedVersion) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_ACCOUNT)) {
            statement.setLong(1, moneyCodec.encode(account.balance()));
            statement.setObject(2, account.id().value());
            statement.setLong(3, expectedVersion);
            return statement.executeUpdate() == 1;
        }
    }

    private void insertTransaction(Connection connection, Transaction transaction) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_TRANSACTION)) {
            statement.setObject(1, transaction.id().value());
            statement.setObject(2, transaction.accountId().value());
            statement.setObject(3, transaction.categoryId().value());
            statement.setString(4, transaction.kind().name());
            statement.setLong(5, moneyCodec.encode(transaction.amount()));
            statement.setString(6, transaction.amount().currency().getCurrencyCode());
            statement.setInt(7, transaction.amount().currency().getDefaultFractionDigits());
            statement.setObject(8, transaction.occurredOn());
            statement.setTimestamp(9, Timestamp.from(transaction.recordedAt()));
            setDescription(statement, 10, transaction.description());
            statement.executeUpdate();
        }
    }

    private void insertTransfer(Connection connection, Transfer transfer) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_TRANSFER)) {
            statement.setObject(1, transfer.id().value());
            statement.setObject(2, transfer.sourceAccountId().value());
            statement.setObject(3, transfer.destinationAccountId().value());
            statement.setLong(4, moneyCodec.encode(transfer.amount()));
            var conversion = transfer.conversion();
            var credited = transfer.destinationAmount();
            statement.setObject(10, conversion == null ? null : moneyCodec.encode(credited));
            statement.setString(
                    11, conversion == null ? null : credited.currency().getCurrencyCode());
            statement.setObject(
                    12, conversion == null ? null : credited.currency().getDefaultFractionDigits());
            statement.setBigDecimal(
                    13, conversion == null ? null : conversion.rate().unitsPerSource());
            statement.setString(
                    14, conversion == null ? null : conversion.rounding().name());
            statement.setString(5, transfer.amount().currency().getCurrencyCode());
            statement.setInt(6, transfer.amount().currency().getDefaultFractionDigits());
            statement.setObject(7, transfer.occurredOn());
            statement.setTimestamp(8, Timestamp.from(transfer.recordedAt()));
            setDescription(statement, 9, transfer.description());
            statement.executeUpdate();
        }
    }

    private static void setDescription(PreparedStatement statement, int index, TransactionDescription description)
            throws SQLException {
        if (description.isEmpty()) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            statement.setString(index, description.value());
        }
    }

    private static boolean versionsMatch(
            AccountId first,
            Long firstVersion,
            Long secondVersion,
            VersionedAccount expectedSource,
            VersionedAccount expectedDestination) {
        if (firstVersion == null || secondVersion == null) {
            return false;
        }
        return first.equals(expectedSource.account().id())
                ? firstVersion == expectedSource.version() && secondVersion == expectedDestination.version()
                : firstVersion == expectedDestination.version() && secondVersion == expectedSource.version();
    }

    private static void requireAccount(
            AccountId transactionAccountId, VersionedAccount expectedAccount, Account updatedAccount) {
        if (!transactionAccountId.equals(expectedAccount.account().id())
                || !transactionAccountId.equals(updatedAccount.id())) {
            throw new IllegalArgumentException("transaction and account identifiers must match");
        }
    }

    private static void requireTransferAccounts(
            Transfer transfer,
            TransferResult result,
            VersionedAccount expectedSource,
            VersionedAccount expectedDestination) {
        if (!transfer.sourceAccountId().equals(expectedSource.account().id())
                || !transfer.destinationAccountId()
                        .equals(expectedDestination.account().id())
                || !transfer.sourceAccountId().equals(result.source().id())
                || !transfer.destinationAccountId().equals(result.destination().id())) {
            throw new IllegalArgumentException("transfer and account identifiers must match");
        }
    }

    private static void rollback(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }
}
