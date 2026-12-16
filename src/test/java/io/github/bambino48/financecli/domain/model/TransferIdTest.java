package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferIdTest {

    private static final String TEXT = "f5e4a5b6-a129-423f-85f4-4b82a439682d";

    @Test
    void parsesAndPrintsUuid() {
        TransferId id = TransferId.from(TEXT);

        assertThat(id.value()).isEqualTo(UUID.fromString(TEXT));
        assertThat(id).hasToString(TEXT);
    }

    @Test
    void rejectsInvalidAndNullValues() {
        assertThatIllegalArgumentException().isThrownBy(() -> TransferId.from("not-a-uuid"));
        assertThatNullPointerException().isThrownBy(() -> TransferId.from(null));
        assertThatNullPointerException().isThrownBy(() -> new TransferId(null));
    }
}
