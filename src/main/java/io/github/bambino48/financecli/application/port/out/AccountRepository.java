package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import java.util.Optional;

/** Persistence boundary for account creation and versioned loading. */
public interface AccountRepository {

    Optional<VersionedAccount> findById(AccountId id);

    /**
     * Atomically adds an account only when its identifier and normalized name are available.
     *
     * @return {@code true} when added; {@code false} on an identifier or normalized-name conflict, with no write
     */
    boolean addIfNameAvailable(Account account);
}
