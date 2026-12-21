package io.github.bambino48.financecli.domain.model;

import java.util.List;

/** An immutable set of posting amounts balanced independently in each currency. */
public record BalancedPostings(List<PostingAmount> postings) {
    public BalancedPostings {
        postings = List.copyOf(postings);
        if (postings.size() < 2) {
            throw new IllegalArgumentException("At least two postings are required");
        }
        if (!PostingBalance.totals(postings).stream().allMatch(PostingBalance::isBalanced)) {
            throw new IllegalArgumentException("Debits and credits must balance in each currency");
        }
    }
}
