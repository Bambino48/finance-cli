package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.Account;
import java.util.List;

/** Input boundary for deterministic, bounded account listing. */
@FunctionalInterface
public interface ListAccountsUseCase {
    List<Account> listAccounts(ListAccountsQuery query);
}
