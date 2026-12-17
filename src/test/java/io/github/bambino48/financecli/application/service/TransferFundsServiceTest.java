package io.github.bambino48.financecli.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.port.in.TransferFundsCommand;
import io.github.bambino48.financecli.application.port.out.FinancialUnitOfWork;
import io.github.bambino48.financecli.application.port.out.InMemoryFinancialStore;
import io.github.bambino48.financecli.application.port.out.PersistenceCommitResult;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransferId;
import io.github.bambino48.financecli.domain.model.TransferResult;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TransferFundsServiceTest {

    private static final Currency XOF = Currency.getInstance("XOF");
    private static final Instant NOW = Instant.parse("2026-01-15T10:15:30Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final LocalDate OCCURRED_ON = LocalDate.parse("2026-01-14");
    private static final AccountId SOURCE_ID = new AccountId(uuid("00000000-0000-0000-0000-000000000001"));
    private static final AccountId DESTINATION_ID = new AccountId(uuid("00000000-0000-0000-0000-000000000002"));
    private static final TransferId TRANSFER_ID = new TransferId(uuid("00000000-0000-0000-0000-000000000031"));

    private final InMemoryFinancialStore store = new InMemoryFinancialStore();

    @BeforeEach
    void setUp() {
        store.addIfNameAvailable(
                Account.open(SOURCE_ID, new AccountName("Cash"), XOF).credit(Money.of("10000", "XOF")));
        store.addIfNameAvailable(Account.open(DESTINATION_ID, new AccountName("Wallet"), XOF));
    }

    @Test
    void commitsEvidenceAndBothAccountEffectsAtomically() {
        TransferFundsService service = service(store);

        TransferResult result = service.transfer(command(SOURCE_ID, DESTINATION_ID));

        assertThat(result.transfer().id()).isEqualTo(TRANSFER_ID);
        assertThat(result.transfer().recordedAt()).isEqualTo(NOW);
        assertThat(store.transfers()).containsExactly(result.transfer());
        assertThat(store.findById(SOURCE_ID).orElseThrow().account().balance()).isEqualTo(Money.of("7500", "XOF"));
        assertThat(store.findById(DESTINATION_ID).orElseThrow().account().balance())
                .isEqualTo(Money.of("2500", "XOF"));
    }

    @Test
    void rejectsEitherMissingAccountWithoutChangingState() {
        AccountId missing = new AccountId(uuid("00000000-0000-0000-0000-000000000099"));

        assertThatThrownBy(() -> service(store).transfer(command(missing, DESTINATION_ID)))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageNotContaining(missing.toString());
        assertThatThrownBy(() -> service(store).transfer(command(SOURCE_ID, missing)))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageNotContaining(missing.toString());
        assertUnchanged();
    }

    @Test
    void translatesCommitConflictWithoutChangingTheStore() {
        TransferFundsService service = service(unitOfWork(PersistenceCommitResult.CONFLICT));

        assertThatThrownBy(() -> service.transfer(command(SOURCE_ID, DESTINATION_ID)))
                .isInstanceOf(FinancialCommitConflictException.class)
                .hasMessage("The financial operation conflicted with a concurrent or duplicate update");
        assertUnchanged();
    }

    @Test
    void validatesServiceBoundaryContracts() {
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferFundsService(null, store, () -> TRANSFER_ID, CLOCK))
                .withMessage("accounts must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferFundsService(store, null, () -> TRANSFER_ID, CLOCK))
                .withMessage("unitOfWork must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferFundsService(store, store, null, CLOCK))
                .withMessage("identifiers must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferFundsService(store, store, () -> TRANSFER_ID, null))
                .withMessage("clock must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> service(store).transfer(null))
                .withMessage("command must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferFundsService(store, store, () -> null, CLOCK)
                        .transfer(command(SOURCE_ID, DESTINATION_ID)))
                .withMessage("generated transfer identifier must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> service(unitOfWork(null)).transfer(command(SOURCE_ID, DESTINATION_ID)))
                .withMessage("persistence result must not be null");
    }

    @Test
    void validatesTransferCommandComponents() {
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferFundsCommand(
                        null, DESTINATION_ID, Money.of("1", "XOF"), OCCURRED_ON, TransactionDescription.empty()))
                .withMessage("sourceAccountId must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferFundsCommand(
                        SOURCE_ID, null, Money.of("1", "XOF"), OCCURRED_ON, TransactionDescription.empty()))
                .withMessage("destinationAccountId must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferFundsCommand(
                        SOURCE_ID, DESTINATION_ID, null, OCCURRED_ON, TransactionDescription.empty()))
                .withMessage("amount must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferFundsCommand(
                        SOURCE_ID, DESTINATION_ID, Money.of("1", "XOF"), null, TransactionDescription.empty()))
                .withMessage("occurredOn must not be null");
        assertThatNullPointerException()
                .isThrownBy(() ->
                        new TransferFundsCommand(SOURCE_ID, DESTINATION_ID, Money.of("1", "XOF"), OCCURRED_ON, null))
                .withMessage("description must not be null");
    }

    private TransferFundsService service(FinancialUnitOfWork unitOfWork) {
        return new TransferFundsService(store, unitOfWork, () -> TRANSFER_ID, CLOCK);
    }

    private static TransferFundsCommand command(AccountId source, AccountId destination) {
        return new TransferFundsCommand(
                source,
                destination,
                Money.of("2500", "XOF"),
                OCCURRED_ON,
                new TransactionDescription("Fictional transfer"));
    }

    private void assertUnchanged() {
        assertThat(store.transfers()).isEmpty();
        assertThat(store.findById(SOURCE_ID).orElseThrow().account().balance()).isEqualTo(Money.of("10000", "XOF"));
        assertThat(store.findById(DESTINATION_ID).orElseThrow().account().balance())
                .isEqualTo(Money.zero(XOF));
    }

    private static FinancialUnitOfWork unitOfWork(PersistenceCommitResult result) {
        return new FinancialUnitOfWork() {
            @Override
            public PersistenceCommitResult recordExternalTransaction(
                    Transaction transaction, VersionedAccount expectedAccount, Account updatedAccount) {
                return result;
            }

            @Override
            public PersistenceCommitResult recordTransfer(
                    TransferResult transfer, VersionedAccount expectedSource, VersionedAccount expectedDestination) {
                return result;
            }
        };
    }

    private static UUID uuid(String value) {
        return UUID.fromString(value);
    }
}
