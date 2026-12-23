package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.ExchangeRate;
import io.github.bambino48.financecli.domain.model.LedgerAccount;
import io.github.bambino48.financecli.domain.model.LedgerEntry;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.PostingBalance;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.Transfer;
import io.github.bambino48.financecli.domain.model.TransferId;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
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
    void projectsSeparateClearingLinesAndReversesTheOriginalAmounts() {
        var transfer = row("TRANSFER", null);
        transfer.put("credited_amount_minor", 500L);
        transfer.put("credited_currency_code", "XOF");
        transfer.put("credited_fraction_digits", 0);
        var original = new PostgreSqlOperationsJournal(QueryJdbcStub.returning(transfer))
                .list(0, 1)
                .getFirst()
                .entry()
                .entries();
        assertThat(original).hasSize(4);
        assertThat(original.get(1).account()).isInstanceOf(LedgerAccount.CurrencyClearing.class);
        assertThat(original.get(3).account()).isInstanceOf(LedgerAccount.CurrencyClearing.class);
        assertThat(original.get(0).posting().debitEffect()).isEqualTo(Money.of("-1.125", "KWD"));
        assertThat(original.get(2).posting().debitEffect()).isEqualTo(Money.of("500", "XOF"));

        transfer.put("reverses_id", new UUID(0, 100));
        var reversed = new PostgreSqlOperationsJournal(QueryJdbcStub.returning(transfer))
                .list(0, 1)
                .getFirst()
                .entry()
                .entries();
        assertThat(reversed.get(0).posting().debitEffect()).isEqualTo(Money.of("1.125", "KWD"));
        assertThat(reversed.get(2).posting().debitEffect()).isEqualTo(Money.of("-500", "XOF"));
    }

    @Test
    void generatedCrossCurrencyTransfersBalanceAndCompensateEveryLedgerAccount() {
        var currencies = List.of("XOF", "EUR", "KWD", "JPY").stream()
                .map(Currency::getInstance)
                .toList();
        var modes = List.of(RoundingMode.DOWN, RoundingMode.UP, RoundingMode.HALF_UP, RoundingMode.HALF_EVEN);
        var random = new Random(0x46585f4c45444745L);
        var codec = new MinorUnitMoneyCodec();

        for (int sample = 0; sample < 1200; sample++) {
            int sourceIndex = sample % currencies.size();
            var from = currencies.get(sourceIndex);
            var to = currencies.get((sourceIndex + 1 + sample / currencies.size() % 3) % currencies.size());
            var row = row("TRANSFER", null);
            var sourceId = new AccountId((UUID) row.get("account_id"));
            var destinationId = new AccountId((UUID) row.get("counterpart_id"));
            long debitedMinor = random.nextLong(1_000, 1_000_000_000L);
            var debited = new Money(BigDecimal.valueOf(debitedMinor, from.getDefaultFractionDigits()), from);
            var source = Account.open(sourceId, new AccountName("Generated debit"), from)
                    .credit(debited);
            var destination = Account.open(destinationId, new AccountName("Generated credit"), to);
            var quote = new ExchangeRate(from, to, BigDecimal.valueOf(random.nextLong(10_000, 999_999), 4));
            var conversion = new Transfer.Conversion(quote, modes.get(sample / 12 % modes.size()));
            var transfer = Transfer.execute(
                    new TransferId((UUID) row.get("id")),
                    source,
                    destination,
                    debited,
                    (LocalDate) row.get("occurred_on"),
                    Instant.EPOCH,
                    TransactionDescription.empty(),
                    conversion);
            var credited = transfer.transfer().destinationAmount();
            row.put("amount_minor", debitedMinor);
            row.put("currency_code", from.getCurrencyCode());
            row.put("currency_fraction_digits", from.getDefaultFractionDigits());
            row.put("credited_amount_minor", codec.encode(credited));
            row.put("credited_currency_code", to.getCurrencyCode());
            row.put("credited_fraction_digits", to.getDefaultFractionDigits());
            var reversal = new HashMap<>(row);
            reversal.put("id", new UUID(0, 100));
            reversal.put("reverses_id", row.get("id"));

            var operations = new PostgreSqlOperationsJournal(QueryJdbcStub.returning(row, reversal)).list(0, 2);
            assertThat(operations).hasSize(2);
            var original = operations.getFirst().entry().entries();
            var inverse = operations.getLast().entry().entries();
            var expectedTotals = List.of(new PostingBalance(debited, debited), new PostingBalance(credited, credited));
            assertThat(PostingBalance.totals(
                            original.stream().map(LedgerEntry::posting).toList()))
                    .as("original totals in generated case %s", sample)
                    .containsExactlyInAnyOrderElementsOf(expectedTotals);
            assertThat(PostingBalance.totals(
                            inverse.stream().map(LedgerEntry::posting).toList()))
                    .as("inverse totals in generated case %s", sample)
                    .containsExactlyInAnyOrderElementsOf(expectedTotals);
            assertThat(original)
                    .hasSize(4)
                    .extracting(LedgerEntry::account)
                    .containsExactlyInAnyOrder(
                            new LedgerAccount.Asset(sourceId, from), new LedgerAccount.CurrencyClearing(from),
                            new LedgerAccount.Asset(destinationId, to), new LedgerAccount.CurrencyClearing(to));
            assertThat(original.stream()
                            .filter(line -> line.account().equals(new LedgerAccount.Asset(sourceId, from)))
                            .findFirst()
                            .orElseThrow()
                            .posting()
                            .debitEffect())
                    .isEqualTo(transfer.source().balance().subtract(source.balance()));
            assertThat(original.stream()
                            .filter(line -> line.account().equals(new LedgerAccount.Asset(destinationId, to)))
                            .findFirst()
                            .orElseThrow()
                            .posting()
                            .debitEffect())
                    .isEqualTo(transfer.destination().balance().subtract(destination.balance()));
            assertThat(inverse).hasSize(original.size());
            for (int line = 0; line < original.size(); line++) {
                assertThat(inverse.get(line).account())
                        .isEqualTo(original.get(line).account());
                assertThat(inverse.get(line).posting().debitEffect())
                        .isEqualTo(original.get(line).posting().debitEffect().negate());
            }
        }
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
        row.put("credited_amount_minor", 1125L);
        row.put("credited_currency_code", "KWD");
        row.put("credited_fraction_digits", 3);
        row.put("occurred_on", LocalDate.of(2028, 2, 29));
        row.put("recorded_at", Timestamp.from(Instant.EPOCH));
        return row;
    }
}
