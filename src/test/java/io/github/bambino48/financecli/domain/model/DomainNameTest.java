package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.InvalidDomainNameException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class DomainNameTest {

    @ParameterizedTest
    @MethodSource("invalidAccountNames")
    void rejectsInvalidAccountNames(String value) {
        assertThatExceptionOfType(InvalidDomainNameException.class).isThrownBy(() -> new AccountName(value));
    }

    private static Stream<String> invalidAccountNames() {
        return Stream.of("", "   ", "Cash\nUnsafe", "A".repeat(101));
    }

    @ParameterizedTest
    @MethodSource("invalidCategoryNames")
    void rejectsInvalidCategoryNames(String value) {
        assertThatExceptionOfType(InvalidDomainNameException.class).isThrownBy(() -> new CategoryName(value));
    }

    private static Stream<String> invalidCategoryNames() {
        return Stream.of("", "\t", "Food\u0000Unsafe", "C".repeat(81));
    }

    @Test
    void trimsNamesAndProducesCaseInsensitiveCompatibilityKeys() {
        AccountName account = new AccountName("  Mobile Money  ");
        CategoryName category = new CategoryName("  TRANSPORT  ");

        assertThat(account.value()).isEqualTo("Mobile Money");
        assertThat(account.normalizedKey()).isEqualTo("mobile money");
        assertThat(account).hasToString("AccountName[redacted]");
        assertThat(category.value()).isEqualTo("TRANSPORT");
        assertThat(category.normalizedKey()).isEqualTo("transport");
        assertThat(category).hasToString("CategoryName[redacted]");
    }

    @Test
    void normalizesUnicodeCompatibilityFormsForUniqueness() {
        AccountName fullWidth = new AccountName("ＣＡＳＨ");
        CategoryName mathematical = new CategoryName("𝐅𝐎𝐎𝐃");

        assertThat(fullWidth.normalizedKey()).isEqualTo("cash");
        assertThat(mathematical.normalizedKey()).isEqualTo("food");
    }

    @Test
    void countsUnicodeCodePointsRatherThanUtf16Units() {
        assertThat(new AccountName("😀".repeat(100)).value()).hasSize(200);
        assertThat(new CategoryName("😀".repeat(80)).value()).hasSize(160);
    }

    @Test
    void rejectsNullNames() {
        assertThatNullPointerException().isThrownBy(() -> new AccountName(null));
        assertThatNullPointerException().isThrownBy(() -> new CategoryName(null));
    }
}
