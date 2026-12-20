package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.port.in.RecordExpenseCommand;
import io.github.bambino48.financecli.application.port.in.RecordIncomeCommand;
import io.github.bambino48.financecli.application.port.out.AccountRepository;
import io.github.bambino48.financecli.application.port.out.CategoryRepository;
import io.github.bambino48.financecli.application.port.out.FinancialUnitOfWork;
import io.github.bambino48.financecli.application.port.out.PostedTransactionLookup;
import io.github.bambino48.financecli.domain.model.RecurringTransaction;
import io.github.bambino48.financecli.domain.model.TransactionId;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import io.github.bambino48.financecli.domain.model.exception.InsufficientFundsException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Posts bounded batches of due occurrences through the atomic external-transaction service. */
public final class PostDueRecurringTransactionsService {
    private static final int MAX_BATCH = 200;

    private final AccountRepository accounts;
    private final CategoryRepository categories;
    private final FinancialUnitOfWork unitOfWork;
    private final PostedTransactionLookup posted;
    private final Clock clock;

    public PostDueRecurringTransactionsService(
            AccountRepository accounts,
            CategoryRepository categories,
            FinancialUnitOfWork unitOfWork,
            PostedTransactionLookup posted,
            Clock clock) {
        this.accounts = Objects.requireNonNull(accounts, "accounts must not be null");
        this.categories = Objects.requireNonNull(categories, "categories must not be null");
        this.unitOfWork = Objects.requireNonNull(unitOfWork, "unitOfWork must not be null");
        this.posted = Objects.requireNonNull(posted, "posted must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /** Posts due occurrences through the supplied date, including that date. */
    public Batch postDue(RecurringTransaction rule, long firstIndex, LocalDate through, int limit) {
        Objects.requireNonNull(rule, "rule must not be null");
        Objects.requireNonNull(through, "through must not be null");
        if (firstIndex < 0) {
            throw new IllegalArgumentException("Occurrence index must not be negative");
        }
        if (limit < 1 || limit > MAX_BATCH) {
            throw new IllegalArgumentException("Batch size must be between 1 and 200");
        }
        long index = firstIndex;
        int recorded = 0;
        int skipped = 0;
        for (int offset = 0; offset < limit; offset++) {
            LocalDate date = rule.occurrenceOn(index);
            if (date.isAfter(through)) {
                break;
            }
            if (post(rule, date)) {
                recorded++;
            } else {
                skipped++;
            }
            index++;
        }
        return new Batch(index, recorded, skipped);
    }

    private boolean post(RecurringTransaction rule, LocalDate date) {
        String key = "finance-cli:recurring:v1:" + rule.id() + ":" + date;
        var id = new TransactionId(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)));
        if (posted.exists(id)) {
            return false;
        }
        var service = new RecordExternalTransactionService(accounts, categories, unitOfWork, () -> id, clock);
        try {
            if (rule.kind() == TransactionKind.INCOME) {
                service.recordIncome(new RecordIncomeCommand(
                        rule.accountId(), rule.amount(), rule.category().id(), date, rule.description()));
            } else {
                service.recordExpense(new RecordExpenseCommand(
                        rule.accountId(), rule.amount(), rule.category().id(), date, rule.description()));
            }
            return true;
        } catch (FinancialCommitConflictException | InsufficientFundsException exception) {
            if (posted.exists(id)) {
                return false;
            }
            throw exception;
        }
    }

    /** The resume index and the number of new and previously committed occurrences. */
    public record Batch(long nextIndex, int recorded, int alreadyPosted) {}
}
