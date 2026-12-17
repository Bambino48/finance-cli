package io.github.bambino48.financecli.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.application.exception.AccountAlreadyExistsException;
import io.github.bambino48.financecli.application.exception.GeneratedIdentifierConflictException;
import io.github.bambino48.financecli.application.port.in.CreateAccountCommand;
import io.github.bambino48.financecli.application.port.out.InMemoryFinancialStore;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Money;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CreateAccountServiceTest {

    private static final Currency XOF = Currency.getInstance("XOF");
    private static final AccountId FIRST_ID = accountId("00000000-0000-0000-0000-000000000001");
    private static final AccountId SECOND_ID = accountId("00000000-0000-0000-0000-000000000002");

    private final InMemoryFinancialStore store = new InMemoryFinancialStore();

    @Test
    void createsAndPersistsAZeroBalanceAccount() {
        CreateAccountService service = new CreateAccountService(store, () -> FIRST_ID);

        Account created = service.create(new CreateAccountCommand(new AccountName("Cash"), XOF));

        assertThat(created.id()).isEqualTo(FIRST_ID);
        assertThat(created.balance()).isEqualTo(Money.zero(XOF));
        assertThat(store.findById(FIRST_ID)).contains(new VersionedAccount(created, 0));
    }

    @Test
    void reportsNormalizedNameConflictWithoutDisclosingTheName() {
        new CreateAccountService(store, () -> FIRST_ID)
                .create(new CreateAccountCommand(new AccountName("Mobile Money"), XOF));
        CreateAccountService duplicate = new CreateAccountService(store, () -> SECOND_ID);

        assertThatThrownBy(() -> duplicate.create(new CreateAccountCommand(new AccountName("MOBILE MONEY"), XOF)))
                .isInstanceOf(AccountAlreadyExistsException.class)
                .hasMessage("An account with the requested name already exists")
                .hasMessageNotContaining("MOBILE MONEY");
        assertThat(store.findById(SECOND_ID)).isEmpty();
    }

    @Test
    void reportsGeneratedIdentifierConflictWithoutDisclosingTheIdentifier() {
        new CreateAccountService(store, () -> FIRST_ID).create(new CreateAccountCommand(new AccountName("Cash"), XOF));
        CreateAccountService duplicateIdentifier = new CreateAccountService(store, () -> FIRST_ID);

        assertThatThrownBy(() -> duplicateIdentifier.create(new CreateAccountCommand(new AccountName("Wallet"), XOF)))
                .isInstanceOf(GeneratedIdentifierConflictException.class)
                .hasMessage("Generated identifier conflicts with an existing account")
                .hasMessageNotContaining(FIRST_ID.value().toString());
    }

    @Test
    void validatesDependenciesCommandAndGeneratedIdentifier() {
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateAccountService(null, () -> FIRST_ID))
                .withMessage("accounts must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateAccountService(store, null))
                .withMessage("identifiers must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateAccountService(store, () -> FIRST_ID).create(null))
                .withMessage("command must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateAccountService(store, () -> null)
                        .create(new CreateAccountCommand(new AccountName("Cash"), XOF)))
                .withMessage("generated account identifier must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateAccountCommand(null, XOF))
                .withMessage("name must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateAccountCommand(new AccountName("Cash"), null))
                .withMessage("currency must not be null");
    }

    private static AccountId accountId(String value) {
        return new AccountId(UUID.fromString(value));
    }
}
