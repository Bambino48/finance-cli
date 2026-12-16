package io.github.bambino48.financecli;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Currency;
import org.junit.jupiter.api.Test;

class ProjectBaselineTest {

    @Test
    void xofUsesZeroFractionDigits() {
        Currency xof = Currency.getInstance("XOF");

        assertThat(xof.getDefaultFractionDigits()).isZero();
    }
}
