package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.port.in.ListAccountsQuery;
import io.github.bambino48.financecli.application.port.in.ListAccountsUseCase;
import io.github.bambino48.financecli.application.port.out.AccountQueryRepository;
import io.github.bambino48.financecli.domain.model.Account;
import java.util.List;
import java.util.Objects;

/** Application service for bounded account-balance listing. */
public final class ListAccountsService implements ListAccountsUseCase {

    private final AccountQueryRepository accounts;

    public ListAccountsService(AccountQueryRepository accounts) {
        this.accounts = Objects.requireNonNull(accounts, "accounts must not be null");
    }

    @Override
    public List<Account> listAccounts(ListAccountsQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        return List.copyOf(Objects.requireNonNull(accounts.findAccounts(query), "account page must not be null"));
    }
}
