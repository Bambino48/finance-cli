package io.github.bambino48.financecli.domain.model;

import java.util.Objects;

/** The direction and positive monetary amount of an accounting posting. */
public record PostingAmount(Side side, Money amount) {
    public enum Side {
        DEBIT,
        CREDIT
    }

    public PostingAmount {
        Objects.requireNonNull(side, "side must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("Posting amounts must be positive");
        }
    }

    /** The effect on a debit-normal account, such as an asset account. */
    public Money debitEffect() {
        return side == Side.DEBIT ? amount : amount.negate();
    }
}
