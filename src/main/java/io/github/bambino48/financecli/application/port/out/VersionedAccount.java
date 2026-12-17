package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.domain.model.Account;
import java.util.Objects;

/** Account state loaded with the optimistic version required for a later commit. */
public record VersionedAccount(Account account, long version) {

    public VersionedAccount {
        Objects.requireNonNull(account, "account must not be null");
        if (version < 0) {
            throw new IllegalArgumentException("version must not be negative");
        }
    }
}
