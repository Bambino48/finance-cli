package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CategoryIdTest {

    private static final String TEXT = "9eebdf59-df42-452c-84bf-d351307f8431";

    @Test
    void parsesAndPrintsUuid() {
        CategoryId id = CategoryId.from(TEXT);

        assertThat(id.value()).isEqualTo(UUID.fromString(TEXT));
        assertThat(id).hasToString(TEXT);
    }

    @Test
    void rejectsInvalidAndNullValues() {
        assertThatIllegalArgumentException().isThrownBy(() -> CategoryId.from("not-a-uuid"));
        assertThatNullPointerException().isThrownBy(() -> CategoryId.from(null));
        assertThatNullPointerException().isThrownBy(() -> new CategoryId(null));
    }
}
