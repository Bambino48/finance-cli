package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountIdTest {

    private static final String TEXT = "2cb2c7f2-0700-4d98-ae66-6a36ad070dd9";

    @Test
    void parsesAndPrintsUuid() {
        AccountId id = AccountId.from(TEXT);

        assertThat(id.value()).isEqualTo(UUID.fromString(TEXT));
        assertThat(id).hasToString(TEXT);
    }

    @Test
    void rejectsInvalidAndNullValues() {
        assertThatIllegalArgumentException().isThrownBy(() -> AccountId.from("not-a-uuid"));
        assertThatNullPointerException().isThrownBy(() -> AccountId.from(null));
        assertThatNullPointerException().isThrownBy(() -> new AccountId(null));
    }
}
