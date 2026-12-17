package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.TransferResult;

/** Input boundary for atomically transferring funds between accounts. */
@FunctionalInterface
public interface TransferFundsUseCase {
    TransferResult transfer(TransferFundsCommand command);
}
