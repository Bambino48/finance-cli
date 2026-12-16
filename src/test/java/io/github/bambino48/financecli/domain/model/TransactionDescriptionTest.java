package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionDescriptionException;
import org.junit.jupiter.api.Test;

class TransactionDescriptionTest {

    @Test
    void acceptsEmptyAndTrimmedDescriptions() {
        TransactionDescription empty = TransactionDescription.empty();
        TransactionDescription description = new TransactionDescription("  Synthetic salary  ");

        assertThat(empty.isEmpty()).isTrue();
        assertThat(empty).isSameAs(TransactionDescription.empty());
        assertThat(description.isEmpty()).isFalse();
        assertThat(description.value()).isEqualTo("Synthetic salary");
        assertThat(empty).hasToString("TransactionDescription[present=false]");
        assertThat(description).hasToString("TransactionDescription[present=true]");
    }

    @Test
    void acceptsFiveHundredUnicodeCodePoints() {
        TransactionDescription description = new TransactionDescription("😀".repeat(500));

        assertThat(description.value()).hasSize(1000);
    }

    @Test
    void rejectsDescriptionsThatAreTooLongOrContainControls() {
        assertThatExceptionOfType(InvalidTransactionDescriptionException.class)
                .isThrownBy(() -> new TransactionDescription("D".repeat(501)))
                .withMessage("Invalid transaction description: must contain at most 500 Unicode characters");
        assertThatExceptionOfType(InvalidTransactionDescriptionException.class)
                .isThrownBy(() -> new TransactionDescription("unsafe\nterminal"))
                .withMessage("Invalid transaction description: must not contain control characters");
    }

    @Test
    void rejectsNullDescription() {
        assertThatNullPointerException().isThrownBy(() -> new TransactionDescription(null));
    }
}
