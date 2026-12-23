package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.port.in.TransferFundsCommand;
import io.github.bambino48.financecli.application.port.in.TransferFundsUseCase;
import io.github.bambino48.financecli.application.port.out.AccountRepository;
import io.github.bambino48.financecli.application.port.out.FinancialUnitOfWork;
import io.github.bambino48.financecli.application.port.out.IdentifierGenerator;
import io.github.bambino48.financecli.application.port.out.PersistenceCommitResult;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.Transfer;
import io.github.bambino48.financecli.domain.model.TransferId;
import io.github.bambino48.financecli.domain.model.TransferResult;
import java.time.Clock;
import java.util.Objects;

/** Coordinates both sides and the evidence of an internal transfer as one atomic commit. */
public final class TransferFundsService implements TransferFundsUseCase {

    private final AccountRepository accounts;
    private final FinancialUnitOfWork unitOfWork;
    private final IdentifierGenerator<TransferId> identifiers;
    private final Clock clock;

    public TransferFundsService(
            AccountRepository accounts,
            FinancialUnitOfWork unitOfWork,
            IdentifierGenerator<TransferId> identifiers,
            Clock clock) {
        this.accounts = Objects.requireNonNull(accounts, "accounts must not be null");
        this.unitOfWork = Objects.requireNonNull(unitOfWork, "unitOfWork must not be null");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public TransferResult transfer(TransferFundsCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        VersionedAccount source =
                accounts.findById(command.sourceAccountId()).orElseThrow(AccountNotFoundException::new);
        VersionedAccount destination =
                accounts.findById(command.destinationAccountId()).orElseThrow(AccountNotFoundException::new);
        TransferId id = Objects.requireNonNull(identifiers.next(), "generated transfer identifier must not be null");
        TransferResult result = Transfer.execute(
                id,
                source.account(),
                destination.account(),
                command.amount(),
                command.occurredOn(),
                clock.instant(),
                command.description(),
                command.conversion());
        PersistenceCommitResult commit = Objects.requireNonNull(
                unitOfWork.recordTransfer(result, source, destination), "persistence result must not be null");
        if (commit == PersistenceCommitResult.CONFLICT) {
            throw new FinancialCommitConflictException();
        }
        return result;
    }
}
