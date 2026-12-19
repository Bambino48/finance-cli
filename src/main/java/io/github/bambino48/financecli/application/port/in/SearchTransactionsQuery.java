package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.application.exception.InvalidDateRangeException;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryId;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/** Validated bounded filters for one account's unified transaction history. */
public record SearchTransactionsQuery(
        AccountId accountId,
        Optional<LocalDate> from,
        Optional<LocalDate> to,
        Optional<CategoryId> categoryId,
        Optional<TransactionEntryKind> kind,
        int offset,
        int limit,
        Optional<BigDecimal> minAmount,
        Optional<BigDecimal> maxAmount,
        TransactionSort sort) {

    public static final int MAX_LIMIT = 200;

    public SearchTransactionsQuery(
            AccountId accountId,
            Optional<LocalDate> from,
            Optional<LocalDate> to,
            Optional<CategoryId> categoryId,
            Optional<TransactionEntryKind> kind,
            int offset,
            int limit) {
        this(
                accountId,
                from,
                to,
                categoryId,
                kind,
                offset,
                limit,
                Optional.empty(),
                Optional.empty(),
                TransactionSort.DATE_DESC);
    }

    public SearchTransactionsQuery {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        Objects.requireNonNull(categoryId, "categoryId must not be null");
        Objects.requireNonNull(kind, "kind must not be null");
        Objects.requireNonNull(sort, "sort must not be null");
        validateAmount(minAmount);
        validateAmount(maxAmount);
        minAmount.ifPresent(minimum -> maxAmount.ifPresent(maximum -> {
            if (minimum.compareTo(maximum) > 0) {
                throw new IllegalArgumentException("minimum amount must not exceed maximum amount");
            }
        }));
        if (from.isPresent() && to.isPresent() && from.orElseThrow().isAfter(to.orElseThrow())) {
            throw new InvalidDateRangeException();
        }
        if (offset < 0) {
            throw new IllegalArgumentException("offset must not be negative");
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be between 1 and 200");
        }
    }

    /** Applies the inclusive semantic filters independently from persistence technology. */
    public boolean includes(TransactionView entry) {
        Objects.requireNonNull(entry, "entry must not be null");
        return accountId.equals(entry.accountId())
                && from.map(first -> !entry.occurredOn().isBefore(first)).orElse(true)
                && to.map(last -> !entry.occurredOn().isAfter(last)).orElse(true)
                && categoryId
                        .map(category ->
                                entry.categoryId().filter(category::equals).isPresent())
                        .orElse(true)
                && kind.map(expected -> expected == entry.kind()).orElse(true)
                && minAmount
                        .map(minimum -> entry.amount().amount().compareTo(minimum) >= 0)
                        .orElse(true)
                && maxAmount
                        .map(maximum -> entry.amount().amount().compareTo(maximum) <= 0)
                        .orElse(true);
    }

    private static void validateAmount(Optional<BigDecimal> amount) {
        amount.ifPresent(value -> {
            if (value.signum() < 0) {
                throw new IllegalArgumentException("amount bounds must be nonnegative");
            }
        });
    }
}
