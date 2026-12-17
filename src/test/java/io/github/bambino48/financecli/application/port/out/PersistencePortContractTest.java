package io.github.bambino48.financecli.application.port.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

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

class PersistencePortContractTest {

    private static final Currency XOF = Currency.getInstance("XOF");
    private static final Instant RECORDED_AT = Instant.parse("2026-01-15T10:15:30Z");
    private static final LocalDate OCCURRED_ON = LocalDate.parse("2026-01-15");

    private final InMemoryFinancialStore store = new InMemoryFinancialStore();

    @Test
    void createsAndLoadsAnInitialVersionedAccount() {
        Account account = account("00000000-0000-0000-0000-000000000001", "Cash");

        assertThat(store.addIfNameAvailable(account)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(store.findById(account.id())).contains(new VersionedAccount(account, 0));
    }

    @Test
    void enforcesNormalizedAccountNameAndIdentifierUniquenessAtomically() {
        Account first = account("00000000-0000-0000-0000-000000000001", "Mobile Money");
        Account sameName = account("00000000-0000-0000-0000-000000000002", "MOBILE MONEY");
        Account sameId = Account.open(first.id(), new AccountName("Wallet"), XOF);

        assertThat(store.addIfNameAvailable(first)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(store.addIfNameAvailable(sameName)).isEqualTo(RepositoryCreateResult.NAME_CONFLICT);
        assertThat(store.addIfNameAvailable(sameId)).isEqualTo(RepositoryCreateResult.IDENTIFIER_CONFLICT);
        assertThat(store.findById(first.id())).contains(new VersionedAccount(first, 0));
    }

    @Test
    void scopesCategoryNameUniquenessToItsType() {
        Category income = category("00000000-0000-0000-0000-000000000011", "Other", CategoryType.INCOME);
        Category duplicateIncome = category("00000000-0000-0000-0000-000000000012", "OTHER", CategoryType.INCOME);
        Category expense = category("00000000-0000-0000-0000-000000000013", "Other", CategoryType.EXPENSE);

        assertThat(store.addIfNameAvailable(income)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(store.addIfNameAvailable(duplicateIncome)).isEqualTo(RepositoryCreateResult.NAME_CONFLICT);
        assertThat(store.addIfNameAvailable(expense)).isEqualTo(RepositoryCreateResult.CREATED);
        assertThat(store.findById(expense.id())).contains(expense);
    }

    @Test
    void commitsExternalHistoryAndBalanceAsOneVersionedWrite() {
        Account account = account("00000000-0000-0000-0000-000000000001", "Cash");
        Category category = category("00000000-0000-0000-0000-000000000011", "Salary", CategoryType.INCOME);
        store.addIfNameAvailable(account);
        store.addIfNameAvailable(category);
        VersionedAccount expected = store.findById(account.id()).orElseThrow();
        Transaction transaction = Transaction.income(
                transactionId("00000000-0000-0000-0000-000000000021"),
                account.id(),
                Money.of("50000", "XOF"),
                category,
                OCCURRED_ON,
                RECORDED_AT,
                TransactionDescription.empty());
        Account updated = account.apply(transaction);

        assertThat(store.recordExternalTransaction(transaction, expected, updated))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
        assertThat(store.findById(account.id())).contains(new VersionedAccount(updated, 1));
        assertThat(store.transactions()).containsExactly(transaction);
    }

    @Test
    void rejectsStaleExternalWriteWithoutPartialHistory() {
        Account account = account("00000000-0000-0000-0000-000000000001", "Cash");
        Category category = category("00000000-0000-0000-0000-000000000011", "Salary", CategoryType.INCOME);
        store.addIfNameAvailable(account);
        VersionedAccount stale = new VersionedAccount(account, 1);
        Transaction transaction = Transaction.income(
                transactionId("00000000-0000-0000-0000-000000000021"),
                account.id(),
                Money.of("50000", "XOF"),
                category,
                OCCURRED_ON,
                RECORDED_AT,
                TransactionDescription.empty());

        assertThat(store.recordExternalTransaction(transaction, stale, account.apply(transaction)))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(store.findById(account.id())).contains(new VersionedAccount(account, 0));
        assertThat(store.transactions()).isEmpty();
    }

    @Test
    void commitsBothTransferSidesAndEvidenceAtomically() {
        Account source = account("00000000-0000-0000-0000-000000000001", "Cash").credit(Money.of("10000", "XOF"));
        Account destination = account("00000000-0000-0000-0000-000000000002", "Wallet");
        store.addIfNameAvailable(source);
        store.addIfNameAvailable(destination);
        TransferResult transfer = transfer(source, destination, "2500");

        assertThat(store.recordTransfer(
                        transfer,
                        store.findById(source.id()).orElseThrow(),
                        store.findById(destination.id()).orElseThrow()))
                .isEqualTo(PersistenceCommitResult.COMMITTED);
        assertThat(store.findById(source.id())).contains(new VersionedAccount(transfer.source(), 1));
        assertThat(store.findById(destination.id())).contains(new VersionedAccount(transfer.destination(), 1));
        assertThat(store.transfers()).containsExactly(transfer.transfer());
    }

    @Test
    void rejectsTransferWhenEitherVersionIsStaleWithoutChangingAnything() {
        Account source = account("00000000-0000-0000-0000-000000000001", "Cash").credit(Money.of("10000", "XOF"));
        Account destination = account("00000000-0000-0000-0000-000000000002", "Wallet");
        store.addIfNameAvailable(source);
        store.addIfNameAvailable(destination);
        TransferResult transfer = transfer(source, destination, "2500");
        VersionedAccount currentSource = store.findById(source.id()).orElseThrow();
        VersionedAccount staleDestination = new VersionedAccount(destination, 1);

        assertThat(store.recordTransfer(transfer, currentSource, staleDestination))
                .isEqualTo(PersistenceCommitResult.CONFLICT);
        assertThat(store.findById(source.id())).contains(new VersionedAccount(source, 0));
        assertThat(store.findById(destination.id())).contains(new VersionedAccount(destination, 0));
        assertThat(store.transfers()).isEmpty();
    }

    @Test
    void validatesVersionAndPortArguments() {
        Account account = account("00000000-0000-0000-0000-000000000001", "Cash");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VersionedAccount(account, -1))
                .withMessage("version must not be negative");
        assertThatNullPointerException()
                .isThrownBy(() -> new VersionedAccount(null, 0))
                .withMessage("account must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> store.addIfNameAvailable((Account) null))
                .withMessage("account must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> store.addIfNameAvailable((Category) null))
                .withMessage("category must not be null");
    }

    private static Account account(String id, String name) {
        return Account.open(new AccountId(UUID.fromString(id)), new AccountName(name), XOF);
    }

    private static Category category(String id, String name, CategoryType type) {
        return new Category(new CategoryId(UUID.fromString(id)), new CategoryName(name), type);
    }

    private static TransactionId transactionId(String id) {
        return new TransactionId(UUID.fromString(id));
    }

    private static TransferResult transfer(Account source, Account destination, String amount) {
        return Transfer.execute(
                new TransferId(UUID.fromString("00000000-0000-0000-0000-000000000031")),
                source,
                destination,
                Money.of(amount, "XOF"),
                OCCURRED_ON,
                RECORDED_AT,
                TransactionDescription.empty());
    }
}
