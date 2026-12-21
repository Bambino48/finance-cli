package io.github.bambino48.financecli.domain.model;

import java.util.Comparator;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Exact debit and credit totals for a single currency. */
public record PostingBalance(Money debits, Money credits) {
    public Money difference() {
        return debits.subtract(credits);
    }

    public boolean isBalanced() {
        return difference().isZero();
    }

    /** Groups posting amounts by currency before comparison or display. */
    public static List<PostingBalance> totals(List<PostingAmount> postings) {
        Map<Currency, PostingBalance> totals = new TreeMap<>(Comparator.comparing(Currency::getCurrencyCode));
        for (var posting : postings) {
            var amount = posting.amount();
            var zero = Money.zero(amount.currency());
            var balance = posting.side() == PostingAmount.Side.DEBIT
                    ? new PostingBalance(amount, zero)
                    : new PostingBalance(zero, amount);
            totals.merge(amount.currency(), balance, PostingBalance::add);
        }
        return List.copyOf(totals.values());
    }

    private PostingBalance add(PostingBalance other) {
        return new PostingBalance(debits.add(other.debits), credits.add(other.credits));
    }
}
