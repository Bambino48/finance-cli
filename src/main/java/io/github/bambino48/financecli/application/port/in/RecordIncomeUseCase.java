package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.Transaction;

/** Input boundary for recording external income atomically. */
@FunctionalInterface
public interface RecordIncomeUseCase {
    Transaction recordIncome(RecordIncomeCommand command);
}
