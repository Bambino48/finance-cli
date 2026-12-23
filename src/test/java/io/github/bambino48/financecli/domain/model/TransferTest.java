package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InsufficientFundsException;
import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionAmountException;
import io.github.bambino48.financecli.domain.model.exception.SameAccountTransferException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferTest {

    private static final TransferId TRANSFER_ID =
            new TransferId(UUID.fromString("f5e4a5b6-a129-423f-85f4-4b82a439682d"));
    private static final AccountId SOURCE_ID = new AccountId(UUID.fromString("2cb2c7f2-0700-4d98-ae66-6a36ad070dd9"));
    private static final AccountId DESTINATION_ID =
            new AccountId(UUID.fromString("f3fbd300-f314-4721-85dc-23fa959c3e8a"));
    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);
    private static final Instant RECORDED_AT = Instant.parse("2026-01-15T10:15:30Z");
    private static final TransactionDescription DESCRIPTION = new TransactionDescription("Synthetic transfer");

    @Test
    void computesBothSidesAndCapturesTransferEvidence() {
        Account source = account(SOURCE_ID, "Wallet", "XOF").credit(Money.of("10000", "XOF"));
        Account destination = account(DESTINATION_ID, "Savings", "XOF").credit(Money.of("2000", "XOF"));

        TransferResult result = Transfer.execute(
                TRANSFER_ID, source, destination, Money.of("2500", "XOF"), DATE, RECORDED_AT, DESCRIPTION);

        assertThat(result.source().balance()).isEqualTo(Money.of("7500", "XOF"));
        assertThat(result.destination().balance()).isEqualTo(Money.of("4500", "XOF"));
        assertThat(result.transfer().id()).isEqualTo(TRANSFER_ID);
        assertThat(result.transfer().sourceAccountId()).isEqualTo(SOURCE_ID);
        assertThat(result.transfer().destinationAccountId()).isEqualTo(DESTINATION_ID);
        assertThat(result.transfer().amount()).isEqualTo(Money.of("2500", "XOF"));
        assertThat(result.transfer().occurredOn()).isEqualTo(DATE);
        assertThat(result.transfer().recordedAt()).isEqualTo(RECORDED_AT);
        assertThat(result.transfer().description()).isEqualTo(DESCRIPTION);
        assertThat(result.transfer())
                .hasToString("Transfer[id=%s, source=%s, destination=%s]", TRANSFER_ID, SOURCE_ID, DESTINATION_ID);
        assertThat(source.balance()).isEqualTo(Money.of("10000", "XOF"));
        assertThat(destination.balance()).isEqualTo(Money.of("2000", "XOF"));
    }

    @Test
    void rejectsTransferToTheSameAccount() {
        Account source = account(SOURCE_ID, "Wallet", "XOF");

        assertThatExceptionOfType(SameAccountTransferException.class)
                .isThrownBy(() -> execute(source, source, Money.of("1", "XOF")))
                .withMessage("Transfer source and destination must differ: " + SOURCE_ID);
    }

    @Test
    void rejectsDifferentAccountCurrencies() {
        Account source = account(SOURCE_ID, "Wallet", "XOF");
        Account destination = account(DESTINATION_ID, "Savings", "EUR");

        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> execute(source, destination, Money.of("1", "XOF")))
                .withMessage("Currency mismatch: expected XOF but was EUR");
    }

    @Test
    void rejectsAmountCurrencyThatDiffersFromAccounts() {
        Account source = account(SOURCE_ID, "Wallet", "XOF");
        Account destination = account(DESTINATION_ID, "Savings", "XOF");

        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> execute(source, destination, Money.of("1.00", "EUR")));
    }

    @Test
    void rejectsZeroAndNegativeAmounts() {
        Account source = account(SOURCE_ID, "Wallet", "XOF");
        Account destination = account(DESTINATION_ID, "Savings", "XOF");

        assertThatExceptionOfType(InvalidTransactionAmountException.class)
                .isThrownBy(() -> execute(source, destination, Money.zero(Currency.getInstance("XOF"))));
        assertThatExceptionOfType(InvalidTransactionAmountException.class)
                .isThrownBy(() -> execute(source, destination, Money.of("-1", "XOF")));
    }

    @Test
    void insufficientFundsExposeNoUpdatedAccount() {
        Account source = account(SOURCE_ID, "Wallet", "XOF").credit(Money.of("100", "XOF"));
        Account destination = account(DESTINATION_ID, "Savings", "XOF");

        assertThatExceptionOfType(InsufficientFundsException.class)
                .isThrownBy(() -> execute(source, destination, Money.of("101", "XOF")));
        assertThat(source.balance()).isEqualTo(Money.of("100", "XOF"));
        assertThat(destination.balance()).isEqualTo(Money.zero(Currency.getInstance("XOF")));
    }

    @Test
    void rejectsNullRequiredValues() {
        Account source = account(SOURCE_ID, "Wallet", "XOF");
        Account destination = account(DESTINATION_ID, "Savings", "XOF");
        Money amount = Money.of("1", "XOF");

        assertThatNullPointerException()
                .isThrownBy(() -> Transfer.execute(null, source, destination, amount, DATE, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(
                        () -> Transfer.execute(TRANSFER_ID, null, destination, amount, DATE, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() -> Transfer.execute(TRANSFER_ID, source, null, amount, DATE, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(
                        () -> Transfer.execute(TRANSFER_ID, source, destination, null, DATE, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() ->
                        Transfer.execute(TRANSFER_ID, source, destination, amount, null, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() -> Transfer.execute(TRANSFER_ID, source, destination, amount, DATE, null, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() -> Transfer.execute(TRANSFER_ID, source, destination, amount, DATE, RECORDED_AT, null));
    }

    @Test
    void resultRejectsNullComponentsInsideTheDomainPackage() {
        Account source = account(SOURCE_ID, "Wallet", "XOF").credit(Money.of("1", "XOF"));
        Account destination = account(DESTINATION_ID, "Savings", "XOF");
        TransferResult valid = execute(source, destination, Money.of("1", "XOF"));

        assertThatNullPointerException()
                .isThrownBy(() -> new TransferResult(null, valid.source(), valid.destination()));
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferResult(valid.transfer(), null, valid.destination()));
        assertThatNullPointerException().isThrownBy(() -> new TransferResult(valid.transfer(), valid.source(), null));
    }

    @Test
    void usesTheExplicitQuoteAndRetainsBothAmounts() {
        var source = account(SOURCE_ID, "Wallet", "EUR").credit(Money.of("5", "EUR"));
        var destination = account(DESTINATION_ID, "Savings", "XOF");
        var rate = new ExchangeRate(source.currency(), destination.currency(), new BigDecimal("600.5"));
        var conversion = new Transfer.Conversion(rate, RoundingMode.HALF_EVEN);

        var result = Transfer.execute(
                TRANSFER_ID, source, destination, Money.of("1", "EUR"), DATE, RECORDED_AT, DESCRIPTION, conversion);

        assertThat(result.source().balance()).isEqualTo(Money.of("4", "EUR"));
        assertThat(result.destination().balance()).isEqualTo(Money.of("600", "XOF"));
        assertThat(result.transfer().amount()).isEqualTo(Money.of("1", "EUR"));
        assertThat(result.transfer().destinationAmount()).isEqualTo(Money.of("600", "XOF"));
        assertThat(result.transfer().conversion()).isEqualTo(conversion);
    }

    @Test
    void rejectsZeroCreditAndQuotesForDifferentCurrencies() {
        var source = account(SOURCE_ID, "Wallet", "EUR").credit(Money.of("5", "EUR"));
        var destination = account(DESTINATION_ID, "Savings", "XOF");
        var rate = new ExchangeRate(source.currency(), destination.currency(), new BigDecimal("0.1"));
        var conversion = new Transfer.Conversion(rate, RoundingMode.DOWN);

        assertThatExceptionOfType(InvalidTransactionAmountException.class)
                .isThrownBy(() -> Transfer.execute(
                        TRANSFER_ID,
                        source,
                        destination,
                        Money.of("1", "EUR"),
                        DATE,
                        RECORDED_AT,
                        DESCRIPTION,
                        conversion));
        var differentDestination = account(DESTINATION_ID, "Savings", "USD");
        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> Transfer.execute(
                        TRANSFER_ID,
                        source,
                        differentDestination,
                        Money.of("1", "EUR"),
                        DATE,
                        RECORDED_AT,
                        DESCRIPTION,
                        conversion));
        assertThat(source.balance()).isEqualTo(Money.of("5", "EUR"));
        assertThat(destination.balance()).isEqualTo(Money.of("0", "XOF"));
    }

    private static TransferResult execute(Account source, Account destination, Money amount) {
        return Transfer.execute(TRANSFER_ID, source, destination, amount, DATE, RECORDED_AT, DESCRIPTION);
    }

    private static Account account(AccountId id, String name, String currencyCode) {
        return Account.open(id, new AccountName(name), Currency.getInstance(currencyCode));
    }
}
