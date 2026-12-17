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
     * @return a precise creation outcome; every conflict leaves the repository unchanged
     */
    RepositoryCreateResult addIfNameAvailable(Account account);
}
