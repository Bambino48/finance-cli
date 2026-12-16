package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InsufficientFundsException;
import io.github.bambino48.financecli.domain.model.exception.InvalidAccountBalanceException;
import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionAmountException;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountTest {

    private static final AccountId ID = new AccountId(UUID.fromString("2cb2c7f2-0700-4d98-ae66-6a36ad070dd9"));
    private static final AccountName NAME = new AccountName("Cash");
    private static final Currency EUR = Currency.getInstance("EUR");

    @Test
    void opensWithAZeroBalanceInTheAccountCurrency() {
        Account account = Account.open(ID, NAME, EUR);

        assertThat(account.balance()).isEqualTo(Money.zero(EUR));
        assertThat(account.currency()).isEqualTo(EUR);
    }

    @Test
    void creditsAndDebitsByReturningNewAccountStates() {
        Account initial = Account.open(ID, NAME, EUR);
        Account credited = initial.credit(Money.of("100.00", "EUR"));
        Account debited = credited.debit(Money.of("40.25", "EUR"));

        assertThat(initial.balance()).isEqualTo(Money.zero(EUR));
        assertThat(credited.balance()).isEqualTo(Money.of("100.00", "EUR"));
        assertThat(debited.balance()).isEqualTo(Money.of("59.75", "EUR"));
        assertThat(debited.id()).isEqualTo(ID);
        assertThat(debited.name()).isEqualTo(NAME);
    }

    @Test
    void permitsDebitingTheExactAvailableBalance() {
        Account funded = Account.open(ID, NAME, EUR).credit(Money.of("10.00", "EUR"));

        assertThat(funded.debit(Money.of("10.00", "EUR")).balance()).isEqualTo(Money.zero(EUR));
    }

    @Test
    void rejectsOverdraftWithoutChangingTheOriginalAccount() {
        Account funded = Account.open(ID, NAME, EUR).credit(Money.of("10.00", "EUR"));

        assertThatExceptionOfType(InsufficientFundsException.class)
                .isThrownBy(() -> funded.debit(Money.of("10.01", "EUR")))
                .withMessage("Insufficient funds for account " + ID);
        assertThat(funded.balance()).isEqualTo(Money.of("10.00", "EUR"));
    }

    @Test
    void rejectsZeroAndNegativeMovements() {
        Account account = Account.open(ID, NAME, EUR);

        assertThatExceptionOfType(InvalidTransactionAmountException.class)
                .isThrownBy(() -> account.credit(Money.zero(EUR)));
        assertThatExceptionOfType(InvalidTransactionAmountException.class)
                .isThrownBy(() -> account.debit(Money.of("-1.00", "EUR")));
    }

    @Test
    void rejectsCurrencyMismatchForStateAndMovements() {
        Money dollars = Money.of("1.00", "USD");
        Account account = Account.open(ID, NAME, EUR);

        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> new Account(ID, NAME, EUR, dollars));
        assertThatExceptionOfType(CurrencyMismatchException.class).isThrownBy(() -> account.credit(dollars));
        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> account.debit(Money.of("1.00", "USD")));
    }

    @Test
    void rejectsNegativeRehydratedBalance() {
        assertThatExceptionOfType(InvalidAccountBalanceException.class)
                .isThrownBy(() -> new Account(ID, NAME, EUR, Money.of("-0.01", "EUR")))
                .withMessage("Account %s cannot have a negative balance", ID);
    }

    @Test
    void rejectsNullComponentsAndMovements() {
        Money zero = Money.zero(EUR);

        assertThatNullPointerException().isThrownBy(() -> new Account(null, NAME, EUR, zero));
        assertThatNullPointerException().isThrownBy(() -> new Account(ID, null, EUR, zero));
        assertThatNullPointerException().isThrownBy(() -> new Account(ID, NAME, null, zero));
        assertThatNullPointerException().isThrownBy(() -> new Account(ID, NAME, EUR, null));
        assertThatNullPointerException().isThrownBy(() -> Account.open(ID, NAME, null));
        Account account = Account.open(ID, NAME, EUR);
        assertThatNullPointerException().isThrownBy(() -> account.credit(null));
        assertThatNullPointerException().isThrownBy(() -> account.debit(null));
    }

    @Test
    void diagnosticTextDoesNotExposeNameOrBalance() {
        Account account = Account.open(ID, NAME, EUR).credit(Money.of("987654.32", "EUR"));

        assertThat(account).hasToString("Account[id=%s, currency=EUR]", ID);
    }
}
