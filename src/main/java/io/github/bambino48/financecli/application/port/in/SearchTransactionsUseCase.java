package io.github.bambino48.financecli.application.port.in;

import java.util.List;

/** Input boundary for deterministic, bounded transaction-history search. */
@FunctionalInterface
public interface SearchTransactionsUseCase {
    List<TransactionView> searchTransactions(SearchTransactionsQuery query);
}
