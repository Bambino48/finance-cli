package io.github.bambino48.financecli.domain.model;

import java.util.Currency;
import java.util.Objects;

/** Identifies an asset, nominal, currency clearing or opening equity account in the ledger. */
public sealed interface LedgerAccount {
    Currency currency();

    record Asset(AccountId accountId, Currency currency) implements LedgerAccount {
        public Asset {
            Objects.requireNonNull(accountId, "accountId must not be null");
            Objects.requireNonNull(currency, "currency must not be null");
        }
    }

    record Nominal(CategoryId categoryId, CategoryType type, Currency currency) implements LedgerAccount {
        public Nominal {
            Objects.requireNonNull(categoryId, "categoryId must not be null");
            Objects.requireNonNull(type, "type must not be null");
            Objects.requireNonNull(currency, "currency must not be null");
        }
    }

    record CurrencyClearing(Currency currency) implements LedgerAccount {
        public CurrencyClearing {
            Objects.requireNonNull(currency, "currency must not be null");
        }
    }

    record OpeningEquity(Currency currency) implements LedgerAccount {
        public OpeningEquity {
            Objects.requireNonNull(currency, "currency must not be null");
        }
    }
}
