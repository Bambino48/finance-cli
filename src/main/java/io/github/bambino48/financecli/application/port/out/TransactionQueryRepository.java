package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import java.util.List;

/** Read boundary for unified external-transaction and transfer history. */
public interface TransactionQueryRepository {

    /** Returns a bounded page ordered by occurred date, audit timestamp and identifier. */
    List<TransactionView> searchTransactions(SearchTransactionsQuery query);
}
