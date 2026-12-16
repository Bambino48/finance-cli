package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransactionIdTest {

    private static final String TEXT = "6fb76875-b128-4a6b-98e1-8b2425f491f4";

    @Test
    void parsesAndPrintsUuid() {
        TransactionId id = TransactionId.from(TEXT);

        assertThat(id.value()).isEqualTo(UUID.fromString(TEXT));
        assertThat(id).hasToString(TEXT);
    }

    @Test
    void rejectsInvalidAndNullValues() {
        assertThatIllegalArgumentException().isThrownBy(() -> TransactionId.from("not-a-uuid"));
        assertThatNullPointerException().isThrownBy(() -> TransactionId.from(null));
        assertThatNullPointerException().isThrownBy(() -> new TransactionId(null));
    }
}
