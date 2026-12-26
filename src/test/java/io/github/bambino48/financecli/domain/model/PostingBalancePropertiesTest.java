package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PostingBalancePropertiesTest {
    private static final long SEED = 0x4A4F55524E414CL;
    private static final int SAMPLE_SIZE = 1_000;

    @Test
    void exactTotalsAreIndependentOfSplittingAndOrderingWithinEachCurrency() {
        var random = new Random(SEED);
        for (int index = 0; index < SAMPLE_SIZE; index++) {
            var postings = new ArrayList<PostingAmount>();
            var expected = new ArrayList<PostingBalance>();
            for (String code : List.of("EUR", "KWD", "XOF")) {
                var first = minor(random.nextLong(1, Long.MAX_VALUE), code);
                var second = minor(random.nextLong(1, Long.MAX_VALUE), code);
                var sum = first.add(second);
                postings.add(new PostingAmount(PostingAmount.Side.DEBIT, first));
                postings.add(new PostingAmount(PostingAmount.Side.DEBIT, second));
                postings.add(new PostingAmount(PostingAmount.Side.CREDIT, sum));
                expected.add(new PostingBalance(sum, sum));
            }
            Collections.shuffle(postings, random);
            var balanced = new BalancedPostings(postings);
            assertThat(PostingBalance.totals(balanced.postings()))
                    .as("seed=%x sample=%d", SEED, index)
                    .containsExactlyElementsOf(expected);
        }
    }

    @Test
    void equalNumericAmountsInDifferentCurrenciesCannotBalance() {
        var random = new Random(SEED);
        for (int index = 0; index < SAMPLE_SIZE; index++) {
            var amount = BigDecimal.valueOf(random.nextLong(1, Long.MAX_VALUE));
            var debit = new PostingAmount(PostingAmount.Side.DEBIT, new Money(amount, Currency.getInstance("XOF")));
            var credit = new PostingAmount(PostingAmount.Side.CREDIT, new Money(amount, Currency.getInstance("KWD")));
            assertThatThrownBy(() -> new BalancedPostings(List.of(debit, credit)))
                    .as("seed=%x sample=%d", SEED, index)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("each currency");
        }
    }

    private static Money minor(long amount, String code) {
        var currency = Currency.getInstance(code);
        return new Money(BigDecimal.valueOf(amount, currency.getDefaultFractionDigits()), currency);
    }
}
