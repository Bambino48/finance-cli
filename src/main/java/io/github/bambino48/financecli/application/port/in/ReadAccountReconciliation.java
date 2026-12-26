package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.Money;
import java.util.List;

@FunctionalInterface
public interface ReadAccountReconciliation {
    /** A null account key checks every account. */
    List<Balance> reconcile(String accountKey);

    record Balance(AccountId account, Money stored, Money journal) {
        public Money difference() {
            return stored.subtract(journal);
        }
    }
}
