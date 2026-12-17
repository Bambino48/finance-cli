package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.SearchTransactionsUseCase;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import io.github.bambino48.financecli.application.port.out.TransactionQueryRepository;
import java.util.List;
import java.util.Objects;

/** Application service for bounded unified transaction-history search. */
public final class SearchTransactionsService implements SearchTransactionsUseCase {

    private final TransactionQueryRepository transactions;

    public SearchTransactionsService(TransactionQueryRepository transactions) {
        this.transactions = Objects.requireNonNull(transactions, "transactions must not be null");
    }

    @Override
    public List<TransactionView> searchTransactions(SearchTransactionsQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        return List.copyOf(
                Objects.requireNonNull(transactions.searchTransactions(query), "transaction page must not be null"));
    }
}
