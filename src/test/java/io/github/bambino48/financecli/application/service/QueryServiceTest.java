package io.github.bambino48.financecli.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.application.exception.InvalidDateRangeException;
import io.github.bambino48.financecli.application.port.in.ListAccountsQuery;
import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.TransactionEntryKind;
import io.github.bambino48.financecli.application.port.in.TransactionView;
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
import io.github.bambino48.financecli.domain.model.Transfer;
import io.github.bambino48.financecli.domain.model.TransferId;
import io.github.bambino48.financecli.domain.model.TransferResult;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QueryServiceTest {

    private static final Currency XOF = Currency.getInstance("XOF");
    private static final AccountId CASH_ID = accountId("00000000-0000-0000-0000-000000000001");
    private static final AccountId BANK_ID = accountId("00000000-0000-0000-0000-000000000002");
    private static final AccountId WALLET_ID = accountId("00000000-0000-0000-0000-000000000003");
    private static final CategoryId INCOME_ID = categoryId("00000000-0000-0000-0000-000000000011");
    private static final CategoryId EXPENSE_ID = categoryId("00000000-0000-0000-0000-000000000012");
    private static final LocalDate JANUARY_10 = LocalDate.parse("2026-01-10");
    private static final LocalDate JANUARY_11 = LocalDate.parse("2026-01-11");
    private static final Instant TEN_AM = Instant.parse("2026-01-10T10:00:00Z");

    private final InMemoryFinancialStore store = new InMemoryFinancialStore();

    @BeforeEach
    void setUp() {
        store.addIfNameAvailable(account(CASH_ID, "Cash", "10000"));
        store.addIfNameAvailable(Account.open(BANK_ID, new AccountName("bank"), XOF));
        store.addIfNameAvailable(Account.open(WALLET_ID, new AccountName("Wallet"), XOF));
        store.addIfNameAvailable(new Category(INCOME_ID, new CategoryName("Salary"), CategoryType.INCOME));
        store.addIfNameAvailable(new Category(EXPENSE_ID, new CategoryName("Food"), CategoryType.EXPENSE));
    }

    @Test
    void listsBoundedAccountPagesInNormalizedNameOrderWithoutTotals() {
        ListAccountsService service = new ListAccountsService(store);

        List<Account> firstPage = service.listAccounts(new ListAccountsQuery(0, 2));
        List<Account> secondPage = service.listAccounts(new ListAccountsQuery(2, 2));

        assertThat(firstPage).extracting(Account::id).containsExactly(BANK_ID, CASH_ID);
        assertThat(secondPage).extracting(Account::id).containsExactly(WALLET_ID);
        assertThat(firstPage).extracting(Account::currency).containsOnly(XOF);
    }

    @Test
    void searchesUnifiedHistoryWithStableOrderingAndTransferClassification() {
        seedHistory();
        SearchTransactionsService service = new SearchTransactionsService(store);

        List<TransactionView> sourceHistory = service.searchTransactions(allFor(CASH_ID));
        List<TransactionView> destinationHistory = service.searchTransactions(allFor(BANK_ID));

        assertThat(sourceHistory)
                .extracting(TransactionView::kind)
                .containsExactly(
                        TransactionEntryKind.TRANSFER_OUT, TransactionEntryKind.INCOME, TransactionEntryKind.EXPENSE);
        assertThat(sourceHistory)
                .extracting(TransactionView::id)
                .containsExactly(
                        uuid("00000000-0000-0000-0000-000000000031"),
                        uuid("00000000-0000-0000-0000-000000000021"),
                        uuid("00000000-0000-0000-0000-000000000022"));
        assertThat(destinationHistory)
                .extracting(TransactionView::kind)
                .containsExactly(TransactionEntryKind.TRANSFER_IN);
        assertThat(destinationHistory.getFirst().categoryId()).isEmpty();
    }

    @Test
    void appliesInclusiveDateCategoryKindAndPageFilters() {
        seedHistory();
        SearchTransactionsService service = new SearchTransactionsService(store);
        SearchTransactionsQuery categoryRange = new SearchTransactionsQuery(
                CASH_ID,
                Optional.of(JANUARY_10),
                Optional.of(JANUARY_10),
                Optional.of(INCOME_ID),
                Optional.of(TransactionEntryKind.INCOME),
                0,
                10);
        SearchTransactionsQuery secondEntry = new SearchTransactionsQuery(
                CASH_ID, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), 1, 1);

        assertThat(service.searchTransactions(categoryRange))
                .singleElement()
                .extracting(TransactionView::kind)
                .isEqualTo(TransactionEntryKind.INCOME);
        assertThat(service.searchTransactions(secondEntry))
                .singleElement()
                .extracting(TransactionView::id)
                .isEqualTo(uuid("00000000-0000-0000-0000-000000000021"));
    }

    @Test
    void validatesQueryBoundsRangesAndServiceContracts() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ListAccountsQuery(-1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new ListAccountsQuery(0, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new ListAccountsQuery(0, 201));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SearchTransactionsQuery(
                        CASH_ID,
                        Optional.of(JANUARY_11),
                        Optional.of(JANUARY_10),
                        Optional.empty(),
                        Optional.empty(),
                        0,
                        10))
                .isInstanceOf(InvalidDateRangeException.class);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SearchTransactionsQuery(
                        CASH_ID, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), -1, 10));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SearchTransactionsQuery(
                        CASH_ID, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), 0, 0));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SearchTransactionsQuery(
                        CASH_ID, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), 0, 201));
        assertThatNullPointerException().isThrownBy(() -> new ListAccountsService(null));
        assertThatNullPointerException().isThrownBy(() -> new ListAccountsService(store).listAccounts(null));
        assertThatNullPointerException().isThrownBy(() -> new SearchTransactionsService(null));
        assertThatNullPointerException()
                .isThrownBy(() -> new SearchTransactionsService(store).searchTransactions(null));
    }

    @Test
    void enforcesCategoryPresenceByEntryClassification() {
        Transaction transaction = income("00000000-0000-0000-0000-000000000021");
        TransactionView external = TransactionView.external(transaction);
        SearchTransactionsQuery afterEntry = new SearchTransactionsQuery(
                CASH_ID, Optional.of(JANUARY_11), Optional.empty(), Optional.empty(), Optional.empty(), 0, 10);
        SearchTransactionsQuery wrongKind = new SearchTransactionsQuery(
                CASH_ID,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.of(TransactionEntryKind.EXPENSE),
                0,
                10);

        assertThat(external.categoryId()).contains(INCOME_ID);
        assertThat(afterEntry.includes(external)).isFalse();
        assertThat(wrongKind.includes(external)).isFalse();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TransactionView(
                        external.id(),
                        CASH_ID,
                        external.amount(),
                        TransactionEntryKind.INCOME,
                        Optional.empty(),
                        JANUARY_10,
                        TEN_AM,
                        TransactionDescription.empty()));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TransactionView(
                        external.id(),
                        CASH_ID,
                        external.amount(),
                        TransactionEntryKind.TRANSFER_IN,
                        Optional.of(INCOME_ID),
                        JANUARY_10,
                        TEN_AM,
                        TransactionDescription.empty()));
    }

    private void seedHistory() {
        commit(income("00000000-0000-0000-0000-000000000021"));
        Transaction expense = Transaction.expense(
                new TransactionId(uuid("00000000-0000-0000-0000-000000000022")),
                CASH_ID,
                Money.of("1000", "XOF"),
                store.findById(EXPENSE_ID).orElseThrow(),
                JANUARY_10,
                TEN_AM,
                TransactionDescription.empty());
        commit(expense);
        VersionedAccount source = store.findById(CASH_ID).orElseThrow();
        VersionedAccount destination = store.findById(BANK_ID).orElseThrow();
        TransferResult transfer = Transfer.execute(
                new TransferId(uuid("00000000-0000-0000-0000-000000000031")),
                source.account(),
                destination.account(),
                Money.of("2000", "XOF"),
                JANUARY_11,
                Instant.parse("2026-01-11T09:00:00Z"),
                TransactionDescription.empty());
        assertThat(store.recordTransfer(transfer, source, destination)).isEqualTo(PersistenceCommitResult.COMMITTED);
    }

    private Transaction income(String id) {
        return Transaction.income(
                new TransactionId(uuid(id)),
                CASH_ID,
                Money.of("5000", "XOF"),
                store.findById(INCOME_ID).orElseThrow(),
                JANUARY_10,
                TEN_AM,
                TransactionDescription.empty());
    }

    private void commit(Transaction transaction) {
        VersionedAccount expected = store.findById(transaction.accountId()).orElseThrow();
        assertThat(store.recordExternalTransaction(
                        transaction, expected, expected.account().apply(transaction)))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
    }

    private static SearchTransactionsQuery allFor(AccountId accountId) {
        return new SearchTransactionsQuery(
                accountId, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), 0, 10);
    }

    private static Account account(AccountId id, String name, String balance) {
        return Account.open(id, new AccountName(name), XOF).credit(Money.of(balance, "XOF"));
    }

    private static AccountId accountId(String value) {
        return new AccountId(uuid(value));
    }

    private static CategoryId categoryId(String value) {
        return new CategoryId(uuid(value));
    }

    private static UUID uuid(String value) {
        return UUID.fromString(value);
    }
}
