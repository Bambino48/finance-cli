package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.application.port.in.ListAccountsQuery;
import io.github.bambino48.financecli.domain.model.Account;
import java.util.List;

/** Read boundary for deterministic account pages. */
public interface AccountQueryRepository {

    /** Returns accounts ordered by normalized name then identifier. */
    List<Account> findAccounts(ListAccountsQuery query);
}
