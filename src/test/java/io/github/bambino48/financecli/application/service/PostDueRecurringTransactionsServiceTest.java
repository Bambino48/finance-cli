package io.github.bambino48.financecli.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlPostedTransactionLookup;
import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.out.InMemoryFinancialStore;
import io.github.bambino48.financecli.application.port.out.PostedTransactionLookup;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.RecurrenceFrequency;
import io.github.bambino48.financecli.domain.model.RecurringTransaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionId;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import io.github.bambino48.financecli.domain.model.exception.InsufficientFundsException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PostDueRecurringTransactionsServiceTest {
    private static final AccountId ACCOUNT = new AccountId(new UUID(0, 1));
    private static final LocalDate FIRST = LocalDate.of(2026, 1, 31);
    private final InMemoryFinancialStore store = new InMemoryFinancialStore();

    @Test
    void schedulesInclusiveBoundedBatchesAndCanReplayFromZero() {
        var rule = setup(TransactionKind.INCOME, "0");
        var service = service(
                id -> store.transactions().stream().anyMatch(row -> row.id().equals(id)));
        LocalDate cutoff = LocalDate.of(2026, 3, 31);

        assertThat(service.postDue(rule, 0, FIRST.minusDays(1), 10))
                .isEqualTo(new PostDueRecurringTransactionsService.Batch(0, 0, 0));
        assertThat(service.postDue(rule, 0, cutoff, 2))
                .isEqualTo(new PostDueRecurringTransactionsService.Batch(2, 2, 0));
        assertThat(service.postDue(rule, 2, cutoff, 10))
                .isEqualTo(new PostDueRecurringTransactionsService.Batch(3, 1, 0));
        assertThat(service.postDue(rule, 0, cutoff, 10))
                .isEqualTo(new PostDueRecurringTransactionsService.Batch(3, 0, 3));
        assertThat(store.transactions())
                .extracting(row -> row.occurredOn())
                .containsExactly(FIRST, LocalDate.of(2026, 2, 28), cutoff);
        assertThat(store.findById(ACCOUNT).orElseThrow().account().balance()).isEqualTo(Money.of("30", "XOF"));
    }

    @Test
    void surfacesUnpostedExpenseFailuresAndSkipsAlreadyPostedExpenses() {
        var rule = setup(TransactionKind.EXPENSE, "10");
        var service = service(
                id -> store.transactions().stream().anyMatch(row -> row.id().equals(id)));
        assertThat(service.postDue(rule, 0, FIRST, 1).recorded()).isEqualTo(1);
        assertThat(service.postDue(rule, 0, FIRST, 1).alreadyPosted()).isEqualTo(1);
        assertThatExceptionOfType(InsufficientFundsException.class)
                .isThrownBy(() -> service.postDue(rule, 1, FIRST.plusMonths(1), 1));
        assertThat(store.transactions()).hasSize(1);
    }

    @Test
    void recognizesAnOccurrenceThatCommitsBetweenItsInitialCheckAndPosting() {
        var rule = setup(TransactionKind.EXPENSE, "10");
        var winner = service(id -> false);
        var checks = new AtomicInteger();
        var contender = service(id -> {
            if (checks.getAndIncrement() == 0) {
                winner.postDue(rule, 0, FIRST, 1);
                return false;
            }
            return store.transactions().stream().anyMatch(row -> row.id().equals(id));
        });
        assertThat(contender.postDue(rule, 0, FIRST, 1).alreadyPosted()).isEqualTo(1);
        assertThat(store.transactions()).hasSize(1);
        assertThat(store.findById(ACCOUNT).orElseThrow().account().balance()).isEqualTo(Money.of("0", "XOF"));
    }

    @Test
    void rejectsInvalidCursorsAndBatchSizes() {
        var rule = setup(TransactionKind.INCOME, "0");
        var service = service(id -> false);
        assertThatIllegalArgumentException().isThrownBy(() -> service.postDue(rule, -1, FIRST, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> service.postDue(rule, 0, FIRST, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> service.postDue(rule, 0, FIRST, 201));
    }

    @Test
    void distinguishesMissingEvidenceFromPersistenceFailures() {
        var id = new TransactionId(new UUID(0, 42));
        assertThat(new PostgreSqlPostedTransactionLookup(QueryJdbcStub.returning(Map.of("found", 1))).exists(id))
                .isTrue();
        assertThat(new PostgreSqlPostedTransactionLookup(QueryJdbcStub.returning()).exists(id))
                .isFalse();
        assertThatExceptionOfType(PersistenceAccessException.class)
                .isThrownBy(() -> new PostgreSqlPostedTransactionLookup(QueryJdbcStub.failing()).exists(id));
    }

    private PostDueRecurringTransactionsService service(PostedTransactionLookup lookup) {
        return new PostDueRecurringTransactionsService(store, store, store, lookup, Clock.systemUTC());
    }

    private RecurringTransaction setup(TransactionKind kind, String balance) {
        var category = new Category(
                new CategoryId(new UUID(0, 2)), new CategoryName("Recurring"), CategoryType.valueOf(kind.name()));
        var amount = Money.of(balance, "XOF");
        store.addIfNameAvailable(new Account(ACCOUNT, new AccountName("Recurring"), amount.currency(), amount));
        store.addIfNameAvailable(category);
        return new RecurringTransaction(
                new UUID(0, 3),
                ACCOUNT,
                category,
                kind,
                Money.of("10", "XOF"),
                FIRST,
                RecurrenceFrequency.MONTHLY,
                TransactionDescription.empty());
    }
}
