package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.CategoryNotFoundException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.port.in.RecordExpenseCommand;
import io.github.bambino48.financecli.application.port.in.RecordExpenseUseCase;
import io.github.bambino48.financecli.application.port.in.RecordIncomeCommand;
import io.github.bambino48.financecli.application.port.in.RecordIncomeUseCase;
import io.github.bambino48.financecli.application.port.out.AccountRepository;
import io.github.bambino48.financecli.application.port.out.CategoryRepository;
import io.github.bambino48.financecli.application.port.out.FinancialUnitOfWork;
import io.github.bambino48.financecli.application.port.out.IdentifierGenerator;
import io.github.bambino48.financecli.application.port.out.PersistenceCommitResult;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionId;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;

/** Coordinates validated external transactions and their account effects as one atomic commit. */
public final class RecordExternalTransactionService implements RecordIncomeUseCase, RecordExpenseUseCase {

    private final AccountRepository accounts;
    private final CategoryRepository categories;
    private final FinancialUnitOfWork unitOfWork;
    private final IdentifierGenerator<TransactionId> identifiers;
    private final Clock clock;

    public RecordExternalTransactionService(
            AccountRepository accounts,
            CategoryRepository categories,
            FinancialUnitOfWork unitOfWork,
            IdentifierGenerator<TransactionId> identifiers,
            Clock clock) {
        this.accounts = Objects.requireNonNull(accounts, "accounts must not be null");
        this.categories = Objects.requireNonNull(categories, "categories must not be null");
        this.unitOfWork = Objects.requireNonNull(unitOfWork, "unitOfWork must not be null");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public Transaction recordIncome(RecordIncomeCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        return record(
                command.accountId(),
                command.amount(),
                command.categoryId(),
                command.occurredOn(),
                command.description(),
                true);
    }

    @Override
    public Transaction recordExpense(RecordExpenseCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        return record(
                command.accountId(),
                command.amount(),
                command.categoryId(),
                command.occurredOn(),
                command.description(),
                false);
    }

    private Transaction record(
            AccountId accountId,
            Money amount,
            CategoryId categoryId,
            LocalDate occurredOn,
            TransactionDescription description,
            boolean income) {
        VersionedAccount expected = accounts.findById(accountId).orElseThrow(AccountNotFoundException::new);
        Category category = categories.findById(categoryId).orElseThrow(CategoryNotFoundException::new);
        TransactionId id =
                Objects.requireNonNull(identifiers.next(), "generated transaction identifier must not be null");
        Transaction transaction = income
                ? Transaction.income(id, accountId, amount, category, occurredOn, clock.instant(), description)
                : Transaction.expense(id, accountId, amount, category, occurredOn, clock.instant(), description);
        Account updated = expected.account().apply(transaction);
        PersistenceCommitResult result = Objects.requireNonNull(
                unitOfWork.recordExternalTransaction(transaction, expected, updated),
                "persistence result must not be null");
        if (result == PersistenceCommitResult.CONFLICT) {
            throw new FinancialCommitConflictException();
        }
        return transaction;
    }
}
