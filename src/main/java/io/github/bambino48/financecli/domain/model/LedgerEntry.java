package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import java.util.Objects;

/** A debit or credit assigned to one ledger account. */
public record LedgerEntry(LedgerAccount account, PostingAmount posting) {
    public LedgerEntry {
        Objects.requireNonNull(account, "account must not be null");
        Objects.requireNonNull(posting, "posting must not be null");
        if (!account.currency().equals(posting.amount().currency())) {
            throw new CurrencyMismatchException(
                    account.currency(), posting.amount().currency());
        }
    }
}
