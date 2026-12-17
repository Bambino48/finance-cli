package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.Transaction;

/** Input boundary for recording an external expense atomically. */
@FunctionalInterface
public interface RecordExpenseUseCase {
    Transaction recordExpense(RecordExpenseCommand command);
}
