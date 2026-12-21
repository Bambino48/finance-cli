package io.github.bambino48.financecli.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** One accounting operation and its ordered, balanced ledger entries. */
public record JournalEntry(
        UUID id,
        LocalDate occurredOn,
        Instant recordedAt,
        TransactionDescription description,
        List<LedgerEntry> entries) {
    public JournalEntry {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(occurredOn, "occurredOn must not be null");
        Objects.requireNonNull(recordedAt, "recordedAt must not be null");
        Objects.requireNonNull(description, "description must not be null");
        entries = List.copyOf(entries);
        new BalancedPostings(entries.stream().map(LedgerEntry::posting).toList());
    }

    @Override
    public String toString() {
        return "JournalEntry[id=%s]".formatted(id);
    }
}
