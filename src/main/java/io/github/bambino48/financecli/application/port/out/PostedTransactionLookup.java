package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.domain.model.TransactionId;

/** Checks for committed external transaction evidence by identifier. */
@FunctionalInterface
public interface PostedTransactionLookup {
    boolean exists(TransactionId id);
}
