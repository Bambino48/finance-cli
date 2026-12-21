package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.LedgerAccount;
import io.github.bambino48.financecli.domain.model.Money;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OperationsJournalTest {
    @Test
    void projectsIncomeExpensesAndTransfersWithExactAmountsAndDistinctOrigins() {
        var journal = new PostgreSqlOperationsJournal(
                QueryJdbcStub.returning(row("EXTERNAL", "INCOME"), row("EXTERNAL", "EXPENSE"), row("TRANSFER", null)));
        var entries = journal.list(0, 3);

        assertThat(entries)
                .extracting(PostgreSqlOperationsJournal.Operation::origin)
                .containsExactly(
                        PostgreSqlOperationsJournal.Origin.EXTERNAL,
                        PostgreSqlOperationsJournal.Origin.EXTERNAL,
                        PostgreSqlOperationsJournal.Origin.TRANSFER);
        assertThat(entries.get(0).entry().entries().getFirst().account()).isInstanceOf(LedgerAccount.Asset.class);
        assertThat(entries.get(1).entry().entries().getFirst().account()).isInstanceOf(LedgerAccount.Nominal.class);
        assertThat(entries.get(2).entry().entries()).allSatisfy(line -> {
            assertThat(line.account()).isInstanceOf(LedgerAccount.Asset.class);
            assertThat(line.posting().amount()).isEqualTo(Money.of("1.125", "KWD"));
        });
    }

    @Test
    void rejectsInvalidPagesAndTranslatesStorageFailures() {
        var journal = new PostgreSqlOperationsJournal(QueryJdbcStub.failing());
        assertThatIllegalArgumentException().isThrownBy(() -> journal.list(-1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> journal.list(0, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> journal.list(0, 201));
        assertThatThrownBy(() -> journal.list(0, 1)).isInstanceOf(PersistenceAccessException.class);
        assertThat(new PostgreSqlOperationsJournal(QueryJdbcStub.returning()).list(0, 1))
                .isEmpty();
    }

    private static Map<String, Object> row(String origin, String kind) {
        var row = new HashMap<String, Object>();
        row.put("origin", origin);
        row.put("transaction_kind", kind);
        row.put("id", new UUID(0, 1));
        row.put("account_id", new UUID(0, 2));
        row.put("counterpart_id", new UUID(0, 3));
        row.put("currency_code", "KWD");
        row.put("currency_fraction_digits", 3);
        row.put("amount_minor", 1125L);
        row.put("occurred_on", LocalDate.of(2028, 2, 29));
        row.put("recorded_at", Timestamp.from(Instant.EPOCH));
        return row;
    }
}
