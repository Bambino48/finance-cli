package io.github.bambino48.financecli.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.application.exception.DuplicateTransactionException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.exception.ImportCategoryNotFoundException;
import io.github.bambino48.financecli.application.port.out.PersistenceCommitResult;
import io.github.bambino48.financecli.application.port.out.TransactionBatchWriter;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionId;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ImportTransactionsServiceTest {
    private static final Instant RECORDED_AT = Instant.parse("2026-01-05T12:00:00Z");
    private static final AccountName NAME = new AccountName("Cash");
    private static final AccountId ID = new AccountId(new UUID(0, 1));
    private static final VersionedAccount ACCOUNT =
            new VersionedAccount(Account.open(ID, NAME, Currency.getInstance("XOF")), 7);
    private static final ImportTransactionsService.Row INCOME = row(2, TransactionKind.INCOME, "Salary");
    private static final ImportTransactionsService.Row EXPENSE = row(3, TransactionKind.EXPENSE, "Food");

    @Test
    void writesOneOrderedBatchWithTheLoadedVersionAndOneTimestamp() {
        var writes = new AtomicInteger();
        var service = service((expected, transactions) -> {
            writes.incrementAndGet();
            assertThat(expected).isSameAs(ACCOUNT);
            assertThat(transactions)
                    .extracting(Transaction::kind)
                    .containsExactly(TransactionKind.INCOME, TransactionKind.EXPENSE);
            assertThat(transactions).extracting(Transaction::accountId).containsOnly(ID);
            assertThat(transactions).extracting(Transaction::recordedAt).containsOnly(RECORDED_AT);
            assertThat(transactions).extracting(Transaction::id).doesNotHaveDuplicates();
            return PersistenceCommitResult.COMMITTED;
        });

        assertThat(service.importBatch(NAME, List.of(INCOME, EXPENSE))).isEqualTo(2);
        assertThat(writes.get()).isEqualTo(1);
    }

    @Test
    void missingCategoryInLaterRowPreventsAnyWrite() {
        var service = service((expected, transactions) -> {
            throw new AssertionError("Incomplete batches must not be passed to storage");
        });

        assertThatThrownBy(() -> service.importBatch(NAME, List.of(INCOME, row(3, TransactionKind.EXPENSE, "Missing"))))
                .isInstanceOfSatisfying(
                        ImportCategoryNotFoundException.class,
                        exception -> assertThat(exception.recordNumber()).isEqualTo(3));
    }

    @Test
    void propagatesDuplicatesAndReportsAnOptimisticConflict() {
        var duplicate = new DuplicateTransactionException();
        var rejected = service((expected, transactions) -> {
            throw duplicate;
        });
        var conflicted = service((expected, transactions) -> PersistenceCommitResult.CONFLICT);
        assertThatThrownBy(() -> rejected.importBatch(NAME, List.of(INCOME))).isSameAs(duplicate);
        assertThatThrownBy(() -> conflicted.importBatch(NAME, List.of(INCOME)))
                .isInstanceOf(FinancialCommitConflictException.class);
    }

    private static ImportTransactionsService service(TransactionBatchWriter writer) {
        var nextId = new AtomicInteger();
        return new ImportTransactionsService(
                name -> NAME.equals(name) ? Optional.of(ACCOUNT) : Optional.empty(),
                (name, type) -> name.value().equals("Missing")
                        ? Optional.empty()
                        : Optional.of(new Category(new CategoryId(new UUID(0, 2)), name, type)),
                writer,
                () -> new TransactionId(new UUID(0, nextId.incrementAndGet())),
                Clock.fixed(RECORDED_AT, ZoneOffset.UTC));
    }

    private static ImportTransactionsService.Row row(long number, TransactionKind kind, String category) {
        return new ImportTransactionsService.Row(
                number,
                kind,
                new CategoryName(category),
                Money.of("25", "XOF"),
                LocalDate.of(2026, 1, 5),
                new TransactionDescription(""));
    }
}
