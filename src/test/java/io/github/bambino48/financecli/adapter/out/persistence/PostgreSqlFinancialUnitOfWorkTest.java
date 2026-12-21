package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.exception.DuplicateTransactionException;
import io.github.bambino48.financecli.application.port.out.PersistenceCommitResult;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionId;
import io.github.bambino48.financecli.domain.model.Transfer;
import io.github.bambino48.financecli.domain.model.TransferId;
import io.github.bambino48.financecli.domain.model.TransferResult;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PostgreSqlFinancialUnitOfWorkTest {
    private static final Currency XOF = Currency.getInstance("XOF");
    private static final Instant NOW = Instant.parse("2026-01-15T10:15:30Z");
    private static final LocalDate TODAY = LocalDate.parse("2026-01-15");

    @Test
    void commitsExternalTransactionAndTransferWithVersionedUpdates() {
        Account source = account("00000000-0000-0000-0000-000000000001", "Cash", "10000");
        Account destination = account("00000000-0000-0000-0000-000000000002", "Wallet", "0");
        Transaction transaction = transaction(source, "500");
        Account credited = source.apply(transaction);
        TransferResult transfer = Transfer.execute(
                new TransferId(UUID.fromString("00000000-0000-0000-0000-000000000031")),
                credited,
                destination,
                Money.of("2500", "XOF"),
                TODAY,
                NOW,
                new TransactionDescription("Move"));

        PostgreSqlFinancialUnitOfWork external = new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L));
        PostgreSqlFinancialUnitOfWork transfers =
                new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(1L, 0L));

        assertThat(external.recordExternalTransaction(transaction, new VersionedAccount(source, 0), credited))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
        assertThat(transfers.recordTransfer(
                        transfer, new VersionedAccount(credited, 1), new VersionedAccount(destination, 0)))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
    }

    @Test
    void recordsABatchAndRejectsAStaleAccountVersion() {
        var account = account("00000000-0000-0000-0000-000000000001", "Cash", "0");
        var batch = java.util.List.of(transaction(account, "100"));
        var expected = new VersionedAccount(account, 0);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L))
                        .recordExternalBatch(expected, batch))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(1L))
                        .recordExternalBatch(expected, batch))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThatExceptionOfType(DuplicateTransactionException.class)
                .isThrownBy(() -> new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L, 0L))
                        .recordExternalBatch(expected, batch));
    }

    @Test
    void distinguishesBatchConflictsAndRollsBackFailures() {
        var account = account("00000000-0000-0000-0000-000000000001", "Cash", "0");
        var batch = java.util.List.of(transaction(account, "100"));
        var expected = new VersionedAccount(account, 0);
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.failing())
                        .recordExternalBatch(expected, java.util.List.of()));
        for (var source : java.util.List.of(
                FinancialJdbcStub.withVersions((Long) null),
                FinancialJdbcStub.withUpdateCount(0, 0L),
                FinancialJdbcStub.withDuplicate("external_transactions_pkey", 0L))) {
            assertThat(new PostgreSqlFinancialUnitOfWork(source).recordExternalBatch(expected, batch))
                    .isEqualTo(PersistenceCommitResult.CONFLICT);
        }
        assertThatExceptionOfType(PersistenceAccessException.class)
                .isThrownBy(() -> new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.failing())
                        .recordExternalBatch(expected, batch));
        var oversized = java.util.List.of(transaction(account, "9223372036854775808"));
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L))
                        .recordExternalBatch(expected, oversized));
    }

    @Test
    void returnsConflictForMissingOrStaleAccountsAndFailedVersionUpdate() {
        Account account = account("00000000-0000-0000-0000-000000000001", "Cash", "0");
        Transaction transaction = transaction(account, "500");
        VersionedAccount expected = new VersionedAccount(account, 0);

        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions((Long) null))
                        .recordExternalTransaction(transaction, expected, account.apply(transaction)))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(2L))
                        .recordExternalTransaction(transaction, expected, account.apply(transaction)))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withUpdateCount(0, 0L))
                        .recordExternalTransaction(transaction, expected, account.apply(transaction)))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
    }

    @Test
    void translatesDuplicateHistoryIdentifiersToConflicts() {
        Account source = account("00000000-0000-0000-0000-000000000001", "Cash", "10000");
        Account destination = account("00000000-0000-0000-0000-000000000002", "Wallet", "0");
        Transaction transaction = transaction(source, "500");
        TransferResult transfer = Transfer.execute(
                new TransferId(UUID.fromString("00000000-0000-0000-0000-000000000031")),
                source,
                destination,
                Money.of("2500", "XOF"),
                TODAY,
                NOW,
                TransactionDescription.empty());

        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withDuplicate("external_transactions_pkey", 0L))
                        .recordExternalTransaction(
                                transaction, new VersionedAccount(source, 0), source.apply(transaction)))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withDuplicate("transfers_pkey", 0L, 0L))
                        .recordTransfer(
                                transfer, new VersionedAccount(source, 0), new VersionedAccount(destination, 0)))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
    }

    @Test
    void returnsConflictWhenEitherTransferAccountIsMissingOrStale() {
        Account source = account("00000000-0000-0000-0000-000000000001", "Cash", "10000");
        Account destination = account("00000000-0000-0000-0000-000000000002", "Wallet", "0");
        TransferResult transfer = transfer(source, destination);
        VersionedAccount expectedSource = new VersionedAccount(source, 0);
        VersionedAccount expectedDestination = new VersionedAccount(destination, 0);

        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(null, 0L))
                        .recordTransfer(transfer, expectedSource, expectedDestination))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L, null))
                        .recordTransfer(transfer, expectedSource, expectedDestination))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(1L, 0L))
                        .recordTransfer(transfer, expectedSource, expectedDestination))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L, 1L))
                        .recordTransfer(transfer, expectedSource, expectedDestination))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withUpdateCount(0, 0L, 0L))
                        .recordTransfer(transfer, expectedSource, expectedDestination))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
    }

    @Test
    void locksTransferAccountsInCanonicalOrderRegardlessOfDirection() {
        Account source = account("00000000-0000-0000-0000-000000000002", "Cash", "10000");
        Account destination = account("00000000-0000-0000-0000-000000000001", "Wallet", "0");
        TransferResult transfer = transfer(source, destination);

        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L, 0L))
                        .recordTransfer(
                                transfer, new VersionedAccount(source, 0), new VersionedAccount(destination, 0)))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(1L, 0L))
                        .recordTransfer(
                                transfer, new VersionedAccount(source, 0), new VersionedAccount(destination, 0)))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L, 1L))
                        .recordTransfer(
                                transfer, new VersionedAccount(source, 0), new VersionedAccount(destination, 0)))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
    }

    @Test
    void redactsUnexpectedSqlFailures() {
        Account account = account("00000000-0000-0000-0000-000000000001", "Cash", "0");
        Transaction transaction = transaction(account, "500");

        assertThatExceptionOfType(PersistenceAccessException.class)
                .isThrownBy(() -> new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.failing())
                        .recordExternalTransaction(
                                transaction, new VersionedAccount(account, 0), account.apply(transaction)))
                .withMessage("PostgreSQL persistence operation failed");
    }

    @Test
    void validatesDependenciesArgumentsAndIdentifierConsistency() {
        Account account = account("00000000-0000-0000-0000-000000000001", "Cash", "0");
        Account other = account("00000000-0000-0000-0000-000000000002", "Wallet", "0");
        Transaction transaction = transaction(account, "500");
        PostgreSqlFinancialUnitOfWork unit = new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L));

        assertThatNullPointerException()
                .isThrownBy(() -> new PostgreSqlFinancialUnitOfWork(null))
                .withMessage("dataSource must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> unit.recordExternalTransaction(null, new VersionedAccount(account, 0), account))
                .withMessage("transaction must not be null");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> unit.recordExternalTransaction(transaction, new VersionedAccount(account, 0), other))
                .withMessage("transaction and account identifiers must match");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> unit.recordExternalTransaction(transaction, new VersionedAccount(other, 0), account))
                .withMessage("transaction and account identifiers must match");
    }

    @Test
    void validatesTransferArgumentsAndEveryAccountIdentifier() {
        Account source = account("00000000-0000-0000-0000-000000000001", "Cash", "10000");
        Account destination = account("00000000-0000-0000-0000-000000000002", "Wallet", "0");
        Account other = account("00000000-0000-0000-0000-000000000003", "Other", "0");
        TransferResult transfer = transfer(source, destination);
        VersionedAccount expectedSource = new VersionedAccount(source, 0);
        VersionedAccount expectedDestination = new VersionedAccount(destination, 0);
        PostgreSqlFinancialUnitOfWork unit = new PostgreSqlFinancialUnitOfWork(FinancialJdbcStub.withVersions(0L, 0L));

        assertThatNullPointerException()
                .isThrownBy(() -> unit.recordTransfer(null, expectedSource, expectedDestination))
                .withMessage("transfer must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> unit.recordTransfer(transfer, null, expectedDestination))
                .withMessage("expectedSource must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> unit.recordTransfer(transfer, expectedSource, null))
                .withMessage("expectedDestination must not be null");
        assertTransferIdentifiersRejected(unit, transfer, new VersionedAccount(other, 0), expectedDestination);
        assertTransferIdentifiersRejected(unit, transfer, expectedSource, new VersionedAccount(other, 0));

        TransferResult wrongSourceResult = transfer(other.credit(Money.of("10000", "XOF")), destination);
        assertTransferIdentifiersRejected(unit, wrongSourceResult, expectedSource, expectedDestination);
        TransferResult wrongDestinationResult = transfer(source, other);
        assertTransferIdentifiersRejected(unit, wrongDestinationResult, expectedSource, expectedDestination);
    }

    private static void assertTransferIdentifiersRejected(
            PostgreSqlFinancialUnitOfWork unit,
            TransferResult transfer,
            VersionedAccount expectedSource,
            VersionedAccount expectedDestination) {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> unit.recordTransfer(transfer, expectedSource, expectedDestination))
                .withMessage("transfer and account identifiers must match");
    }

    private static Account account(String id, String name, String balance) {
        Account account = Account.open(new AccountId(UUID.fromString(id)), new AccountName(name), XOF);
        return balance.equals("0") ? account : account.credit(Money.of(balance, "XOF"));
    }

    private static Transaction transaction(Account account, String amount) {
        Category category = new Category(
                new CategoryId(UUID.fromString("00000000-0000-0000-0000-000000000011")),
                new CategoryName("Salary"),
                CategoryType.INCOME);
        return Transaction.income(
                new TransactionId(UUID.fromString("00000000-0000-0000-0000-000000000021")),
                account.id(),
                Money.of(amount, "XOF"),
                category,
                TODAY,
                NOW,
                TransactionDescription.empty());
    }

    private static TransferResult transfer(Account source, Account destination) {
        return Transfer.execute(
                new TransferId(UUID.fromString("00000000-0000-0000-0000-000000000031")),
                source,
                destination,
                Money.of("2500", "XOF"),
                TODAY,
                NOW,
                TransactionDescription.empty());
    }
}
