package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.Account;

/** Creates one zero-balance account. */
@FunctionalInterface
public interface CreateAccountUseCase {

    Account create(CreateAccountCommand command);
}
