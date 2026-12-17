package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.exception.AccountAlreadyExistsException;
import io.github.bambino48.financecli.application.exception.GeneratedIdentifierConflictException;
import io.github.bambino48.financecli.application.port.in.CreateAccountCommand;
import io.github.bambino48.financecli.application.port.in.CreateAccountUseCase;
import io.github.bambino48.financecli.application.port.out.AccountRepository;
import io.github.bambino48.financecli.application.port.out.IdentifierGenerator;
import io.github.bambino48.financecli.application.port.out.RepositoryCreateResult;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import java.util.Objects;

/** Application service for atomic zero-balance account creation. */
public final class CreateAccountService implements CreateAccountUseCase {

    private final AccountRepository accounts;
    private final IdentifierGenerator<AccountId> identifiers;

    public CreateAccountService(AccountRepository accounts, IdentifierGenerator<AccountId> identifiers) {
        this.accounts = Objects.requireNonNull(accounts, "accounts must not be null");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers must not be null");
    }

    @Override
    public Account create(CreateAccountCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        AccountId id = Objects.requireNonNull(identifiers.next(), "generated account identifier must not be null");
        Account account = Account.open(id, command.name(), command.currency());
        RepositoryCreateResult result = accounts.addIfNameAvailable(account);
        return switch (result) {
            case CREATED -> account;
            case NAME_CONFLICT -> throw new AccountAlreadyExistsException();
            case IDENTIFIER_CONFLICT -> throw new GeneratedIdentifierConflictException("account");
        };
    }
}
