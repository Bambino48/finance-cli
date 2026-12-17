package io.github.bambino48.financecli.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.CategoryNotFoundException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.port.in.RecordExpenseCommand;
import io.github.bambino48.financecli.application.port.in.RecordIncomeCommand;
import io.github.bambino48.financecli.application.port.out.FinancialUnitOfWork;
import io.github.bambino48.financecli.application.port.out.InMemoryFinancialStore;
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
import io.github.bambino48.financecli.domain.model.TransferResult;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RecordExternalTransactionServiceTest {

    private static final Currency XOF = Currency.getInstance("XOF");
    private static final Instant NOW = Instant.parse("2026-01-15T10:15:30Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final LocalDate OCCURRED_ON = LocalDate.parse("2026-01-14");
    private static final AccountId ACCOUNT_ID = new AccountId(uuid("00000000-0000-0000-0000-000000000001"));
    private static final CategoryId INCOME_CATEGORY_ID = new CategoryId(uuid("00000000-0000-0000-0000-000000000011"));
    private static final CategoryId EXPENSE_CATEGORY_ID = new CategoryId(uuid("00000000-0000-0000-0000-000000000012"));
    private static final TransactionId TRANSACTION_ID = new TransactionId(uuid("00000000-0000-0000-0000-000000000021"));

    private final InMemoryFinancialStore store = new InMemoryFinancialStore();

    @BeforeEach
    void setUp() {
        store.addIfNameAvailable(
                Account.open(ACCOUNT_ID, new AccountName("Cash"), XOF).credit(Money.of("10000", "XOF")));
        store.addIfNameAvailable(new Category(INCOME_CATEGORY_ID, new CategoryName("Salary"), CategoryType.INCOME));
        store.addIfNameAvailable(new Category(EXPENSE_CATEGORY_ID, new CategoryName("Food"), CategoryType.EXPENSE));
    }

    @Test
    void recordsIncomeAndItsBalanceEffectAtomically() {
        RecordExternalTransactionService service = service(store);

        Transaction transaction = service.recordIncome(new RecordIncomeCommand(
                ACCOUNT_ID,
                Money.of("5000", "XOF"),
                INCOME_CATEGORY_ID,
                OCCURRED_ON,
                new TransactionDescription("Fictional salary")));

        assertThat(transaction.id()).isEqualTo(TRANSACTION_ID);
        assertThat(transaction.recordedAt()).isEqualTo(NOW);
        assertThat(store.transactions()).containsExactly(transaction);
        assertThat(store.findById(ACCOUNT_ID).orElseThrow().account().balance()).isEqualTo(Money.of("15000", "XOF"));
    }

    @Test
    void recordsExpenseAndItsBalanceEffectAtomically() {
        RecordExternalTransactionService service = service(store);

        Transaction transaction = service.recordExpense(new RecordExpenseCommand(
                ACCOUNT_ID, Money.of("2500", "XOF"), EXPENSE_CATEGORY_ID, OCCURRED_ON, TransactionDescription.empty()));

        assertThat(store.transactions()).containsExactly(transaction);
        assertThat(store.findById(ACCOUNT_ID).orElseThrow().account().balance()).isEqualTo(Money.of("7500", "XOF"));
    }

    @Test
    void rejectsMissingResourcesWithoutChangingState() {
        AccountId missingAccount = new AccountId(uuid("00000000-0000-0000-0000-000000000099"));
        CategoryId missingCategory = new CategoryId(uuid("00000000-0000-0000-0000-000000000098"));

        assertThatThrownBy(() -> service(store)
                        .recordIncome(new RecordIncomeCommand(
                                missingAccount,
                                Money.of("5000", "XOF"),
                                INCOME_CATEGORY_ID,
                                OCCURRED_ON,
                                TransactionDescription.empty())))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessage("The requested account was not found")
                .hasMessageNotContaining(missingAccount.toString());
        assertThatThrownBy(() -> service(store)
                        .recordExpense(new RecordExpenseCommand(
                                ACCOUNT_ID,
                                Money.of("2500", "XOF"),
                                missingCategory,
                                OCCURRED_ON,
                                TransactionDescription.empty())))
                .isInstanceOf(CategoryNotFoundException.class)
                .hasMessage("The requested category was not found")
                .hasMessageNotContaining(missingCategory.toString());
        assertThat(store.transactions()).isEmpty();
        assertThat(store.findById(ACCOUNT_ID).orElseThrow().account().balance()).isEqualTo(Money.of("10000", "XOF"));
    }

    @Test
    void translatesCommitConflictWithoutChangingTheStore() {
        RecordExternalTransactionService service = service(unitOfWork(PersistenceCommitResult.CONFLICT));

        assertThatThrownBy(() -> service.recordIncome(new RecordIncomeCommand(
                        ACCOUNT_ID,
                        Money.of("5000", "XOF"),
                        INCOME_CATEGORY_ID,
                        OCCURRED_ON,
                        TransactionDescription.empty())))
                .isInstanceOf(FinancialCommitConflictException.class)
                .hasMessage("The financial operation conflicted with a concurrent or duplicate update");
        assertThat(store.transactions()).isEmpty();
        assertThat(store.findById(ACCOUNT_ID).orElseThrow().account().balance()).isEqualTo(Money.of("10000", "XOF"));
    }

    @Test
    void validatesServiceBoundaryContracts() {
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExternalTransactionService(null, store, store, () -> TRANSACTION_ID, CLOCK))
                .withMessage("accounts must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExternalTransactionService(store, null, store, () -> TRANSACTION_ID, CLOCK))
                .withMessage("categories must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExternalTransactionService(store, store, null, () -> TRANSACTION_ID, CLOCK))
                .withMessage("unitOfWork must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExternalTransactionService(store, store, store, null, CLOCK))
                .withMessage("identifiers must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExternalTransactionService(store, store, store, () -> TRANSACTION_ID, null))
                .withMessage("clock must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> service(store).recordIncome(null))
                .withMessage("command must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> service(store).recordExpense(null))
                .withMessage("command must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExternalTransactionService(store, store, store, () -> null, CLOCK)
                        .recordIncome(new RecordIncomeCommand(
                                ACCOUNT_ID,
                                Money.of("1", "XOF"),
                                INCOME_CATEGORY_ID,
                                OCCURRED_ON,
                                TransactionDescription.empty())))
                .withMessage("generated transaction identifier must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> service(unitOfWork(null))
                        .recordIncome(new RecordIncomeCommand(
                                ACCOUNT_ID,
                                Money.of("1", "XOF"),
                                INCOME_CATEGORY_ID,
                                OCCURRED_ON,
                                TransactionDescription.empty())))
                .withMessage("persistence result must not be null");
    }

    @Test
    void validatesIncomeAndExpenseCommandComponents() {
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordIncomeCommand(
                        null, Money.of("1", "XOF"), INCOME_CATEGORY_ID, OCCURRED_ON, TransactionDescription.empty()))
                .withMessage("accountId must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordIncomeCommand(
                        ACCOUNT_ID, null, INCOME_CATEGORY_ID, OCCURRED_ON, TransactionDescription.empty()))
                .withMessage("amount must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordIncomeCommand(
                        ACCOUNT_ID, Money.of("1", "XOF"), null, OCCURRED_ON, TransactionDescription.empty()))
                .withMessage("categoryId must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordIncomeCommand(
                        ACCOUNT_ID, Money.of("1", "XOF"), INCOME_CATEGORY_ID, null, TransactionDescription.empty()))
                .withMessage("occurredOn must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordIncomeCommand(
                        ACCOUNT_ID, Money.of("1", "XOF"), INCOME_CATEGORY_ID, OCCURRED_ON, null))
                .withMessage("description must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExpenseCommand(
                        null, Money.of("1", "XOF"), EXPENSE_CATEGORY_ID, OCCURRED_ON, TransactionDescription.empty()))
                .withMessage("accountId must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExpenseCommand(
                        ACCOUNT_ID, null, EXPENSE_CATEGORY_ID, OCCURRED_ON, TransactionDescription.empty()))
                .withMessage("amount must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExpenseCommand(
                        ACCOUNT_ID, Money.of("1", "XOF"), null, OCCURRED_ON, TransactionDescription.empty()))
                .withMessage("categoryId must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExpenseCommand(
                        ACCOUNT_ID, Money.of("1", "XOF"), EXPENSE_CATEGORY_ID, null, TransactionDescription.empty()))
                .withMessage("occurredOn must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new RecordExpenseCommand(
                        ACCOUNT_ID, Money.of("1", "XOF"), EXPENSE_CATEGORY_ID, OCCURRED_ON, null))
                .withMessage("description must not be null");
    }

    private RecordExternalTransactionService service(FinancialUnitOfWork unitOfWork) {
        return new RecordExternalTransactionService(store, store, unitOfWork, () -> TRANSACTION_ID, CLOCK);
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
