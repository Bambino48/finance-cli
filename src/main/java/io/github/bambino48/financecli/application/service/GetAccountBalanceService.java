package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Money;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** Reads the balance of a single account by its domain-normalized name. */
public final class GetAccountBalanceService {
    private final Function<AccountName, Optional<Account>> lookup;

    public GetAccountBalanceService(Function<AccountName, Optional<Account>> lookup) {
        this.lookup = Objects.requireNonNull(lookup, "lookup must not be null");
    }

    public Optional<Money> balance(AccountName name) {
        return lookup.apply(Objects.requireNonNull(name, "name must not be null"))
                .map(Account::balance);
    }
}
