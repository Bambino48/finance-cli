package io.github.bambino48.financecli.domain.model;

import static io.github.bambino48.financecli.domain.model.PostingAmount.Side.CREDIT;
import static io.github.bambino48.financecli.domain.model.PostingAmount.Side.DEBIT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BalancedPostingsTest {
    @Test
    void balancesSplitPostingsExactlyAndPreservesDebitAndCreditEffects() {
        var debit = posting(DEBIT, "0.300", "KWD");
        var credit = posting(CREDIT, "0.100", "KWD");
        var remainder = posting(CREDIT, "0.200", "KWD");
        var input = new ArrayList<>(List.of(debit, credit, remainder));
        var balanced = new BalancedPostings(input);
        input.clear();

        assertThat(balanced.postings()).containsExactly(debit, credit, remainder);
        assertThat(debit.debitEffect()).isEqualTo(Money.of("0.300", "KWD"));
        assertThat(credit.debitEffect()).isEqualTo(Money.of("-0.100", "KWD"));
    }

    @Test
    void requiresEachCurrencyToBalanceIndependently() {
        var debit = posting(DEBIT, "10", "XOF");
        var credit = posting(CREDIT, "10", "KWD");
        assertThatIllegalArgumentException().isThrownBy(() -> new BalancedPostings(List.of(debit, credit)));
        var balanced =
                new BalancedPostings(List.of(debit, credit, posting(CREDIT, "10", "XOF"), posting(DEBIT, "10", "KWD")));
        assertThat(balanced.postings()).hasSize(4);
    }

    @Test
    void rejectsIncompleteOrUnbalancedPostingGroups() {
        var debit = posting(DEBIT, "10", "XOF");
        assertThatIllegalArgumentException().isThrownBy(() -> new BalancedPostings(List.of(debit)));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new BalancedPostings(List.of(debit, posting(CREDIT, "9", "XOF"))));
    }

    @Test
    void rejectsInvalidPostingAmounts() {
        assertThatIllegalArgumentException().isThrownBy(() -> posting(DEBIT, "0", "XOF"));
        assertThatIllegalArgumentException().isThrownBy(() -> posting(CREDIT, "-1", "XOF"));
        assertThatNullPointerException().isThrownBy(() -> new PostingAmount(null, Money.of("1", "XOF")));
        assertThatNullPointerException().isThrownBy(() -> new PostingAmount(DEBIT, null));
    }

    private static PostingAmount posting(PostingAmount.Side side, String amount, String currency) {
        return new PostingAmount(side, Money.of(amount, currency));
    }
}
