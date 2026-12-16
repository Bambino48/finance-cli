package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.AccountMismatchException;
import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InsufficientFundsException;
import io.github.bambino48.financecli.domain.model.exception.InvalidAccountBalanceException;
import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionAmountException;
import java.util.Currency;
import java.util.Objects;

/** An immutable, single-currency financial account with a no-overdraft policy. */
public record Account(AccountId id, AccountName name, Currency currency, Money balance) {

    public Account {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
        Objects.requireNonNull(balance, "balance must not be null");
        if (!currency.equals(balance.currency())) {
            throw new CurrencyMismatchException(currency, balance.currency());
        }
        if (balance.isNegative()) {
            throw new InvalidAccountBalanceException(id);
        }
    }

    public static Account open(AccountId id, AccountName name, Currency currency) {
        return new Account(id, name, currency, Money.zero(currency));
    }

    /** Returns a new account state after crediting a strictly positive amount. */
    public Account credit(Money amount) {
        requirePositive(amount);
        return withBalance(balance.add(amount));
    }

    /** Returns a new account state after debiting a strictly positive affordable amount. */
    public Account debit(Money amount) {
        requirePositive(amount);
        if (balance.compareAmount(amount) < 0) {
            throw new InsufficientFundsException(id);
        }
        return withBalance(balance.subtract(amount));
    }

    /** Applies an external transaction targeting this account. */
    public Account apply(Transaction transaction) {
        Objects.requireNonNull(transaction, "transaction must not be null");
        if (!id.equals(transaction.accountId())) {
            throw new AccountMismatchException(id, transaction.accountId());
        }
        return switch (transaction.kind()) {
            case INCOME -> credit(transaction.amount());
            case EXPENSE -> debit(transaction.amount());
        };
    }

    /** Avoids accidental disclosure of account names and balances in diagnostic output. */
    @Override
    public String toString() {
        return "Account[id=%s, currency=%s]".formatted(id, currency.getCurrencyCode());
    }

    private Account withBalance(Money newBalance) {
        return new Account(id, name, currency, newBalance);
    }

    private static void requirePositive(Money amount) {
        Objects.requireNonNull(amount, "amount must not be null");
        if (!amount.isPositive()) {
            throw new InvalidTransactionAmountException();
        }
    }
}
