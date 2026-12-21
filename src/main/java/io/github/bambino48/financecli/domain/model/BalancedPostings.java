package io.github.bambino48.financecli.domain.model;

import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** An immutable set of posting amounts balanced independently in each currency. */
public record BalancedPostings(List<PostingAmount> postings) {
    public BalancedPostings {
        postings = List.copyOf(postings);
        if (postings.size() < 2) {
            throw new IllegalArgumentException("At least two postings are required");
        }
        Map<Currency, Money> netByCurrency = new HashMap<>();
        for (var posting : postings) {
            var effect = posting.debitEffect();
            netByCurrency.merge(effect.currency(), effect, Money::add);
        }
        if (netByCurrency.values().stream().anyMatch(total -> !total.isZero())) {
            throw new IllegalArgumentException("Debits and credits must balance in each currency");
        }
    }
}
