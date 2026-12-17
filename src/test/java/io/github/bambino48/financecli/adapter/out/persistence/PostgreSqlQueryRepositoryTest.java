package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.port.in.ListAccountsQuery;
import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.TransactionEntryKind;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryId;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PostgreSqlQueryRepositoryTest {
    private static final UUID ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID CATEGORY_ID = UUID.fromString("00000000-0000-0000-0000-000000000011");
    private static final LocalDate TODAY = LocalDate.parse("2026-01-15");
    private static final Instant NOW = Instant.parse("2026-01-15T10:15:30Z");

    @Test
    void mapsBoundedAccountPagesToImmutableDomainSnapshots() {
        PostgreSqlAccountQueryRepository repository = new PostgreSqlAccountQueryRepository(QueryJdbcStub.returning(
                accountRow(ACCOUNT_ID, "Cash", 2500L),
                accountRow(UUID.fromString("00000000-0000-0000-0000-000000000002"), "Wallet", 0L)));

        var accounts = repository.findAccounts(new ListAccountsQuery(0, 2));

        assertThat(accounts).extracting(account -> account.name().value()).containsExactly("Cash", "Wallet");
        assertThat(accounts.getFirst().balance().amount()).isEqualByComparingTo("2500");
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(accounts::clear);
    }

    @Test
    void mapsExternalAndTransferRowsWithDescriptionsAndCategories() {
        UUID incomeId = UUID.fromString("00000000-0000-0000-0000-000000000021");
        UUID transferId = UUID.fromString("00000000-0000-0000-0000-000000000031");
        PostgreSqlTransactionQueryRepository repository =
                new PostgreSqlTransactionQueryRepository(QueryJdbcStub.returning(
                        historyRow(incomeId, "INCOME", CATEGORY_ID, null),
                        historyRow(transferId, "TRANSFER_OUT", null, "Move")));
        SearchTransactionsQuery query = new SearchTransactionsQuery(
                new AccountId(ACCOUNT_ID),
                Optional.of(TODAY),
                Optional.of(TODAY),
                Optional.of(new CategoryId(CATEGORY_ID)),
                Optional.of(TransactionEntryKind.INCOME),
                0,
                10);

        var history = repository.searchTransactions(query);

        assertThat(history)
                .extracting(entry -> entry.kind())
                .containsExactly(TransactionEntryKind.INCOME, TransactionEntryKind.TRANSFER_OUT);
        assertThat(history.getFirst().categoryId()).contains(new CategoryId(CATEGORY_ID));
        assertThat(history.getFirst().description().isEmpty()).isTrue();
        assertThat(history.getLast().categoryId()).isEmpty();
        assertThat(history.getLast().description().value()).isEqualTo("Move");
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(history::clear);
    }

    @Test
    void validatesDependenciesAndQueriesAndRedactsSqlFailures() {
        assertThatNullPointerException()
                .isThrownBy(() -> new PostgreSqlAccountQueryRepository(null))
                .withMessage("dataSource must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new PostgreSqlTransactionQueryRepository(null))
                .withMessage("dataSource must not be null");

        PostgreSqlAccountQueryRepository accounts = new PostgreSqlAccountQueryRepository(QueryJdbcStub.returning());
        PostgreSqlTransactionQueryRepository history =
                new PostgreSqlTransactionQueryRepository(QueryJdbcStub.returning());
        assertThatNullPointerException()
                .isThrownBy(() -> accounts.findAccounts(null))
                .withMessage("query must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> history.searchTransactions(null))
                .withMessage("query must not be null");

        assertThatExceptionOfType(PersistenceAccessException.class)
                .isThrownBy(() -> new PostgreSqlAccountQueryRepository(QueryJdbcStub.failing())
                        .findAccounts(new ListAccountsQuery(0, 1)))
                .withMessage("PostgreSQL persistence operation failed");
        assertThatExceptionOfType(PersistenceAccessException.class)
                .isThrownBy(() -> new PostgreSqlTransactionQueryRepository(QueryJdbcStub.failing())
                        .searchTransactions(allHistory()))
                .withMessage("PostgreSQL persistence operation failed");
    }

    @Test
    void returnsEmptySnapshotsWhenNoRowsMatch() {
        assertThat(new PostgreSqlAccountQueryRepository(QueryJdbcStub.returning())
                        .findAccounts(new ListAccountsQuery(0, 1)))
                .isEmpty();
        assertThat(new PostgreSqlTransactionQueryRepository(QueryJdbcStub.returning()).searchTransactions(allHistory()))
                .isEmpty();
    }

    private static SearchTransactionsQuery allHistory() {
        return new SearchTransactionsQuery(
                new AccountId(ACCOUNT_ID),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                0,
                10);
    }

    private static Map<String, Object> accountRow(UUID id, String name, long balance) {
        return Map.of(
                "id", id,
                "display_name", name,
                "currency_code", "XOF",
                "currency_fraction_digits", 0,
                "balance_minor", balance);
    }

    private static Map<String, Object> historyRow(UUID id, String kind, UUID categoryId, String description) {
        Map<String, Object> row = new HashMap<>(Map.of(
                "id",
                id,
                "account_id",
                ACCOUNT_ID,
                "amount_minor",
                500L,
                "currency_code",
                "XOF",
                "currency_fraction_digits",
                0,
                "entry_kind",
                kind,
                "occurred_on",
                TODAY,
                "recorded_at",
                Timestamp.from(NOW)));
        row.put("category_id", categoryId);
        row.put("description", description);
        return row;
    }
}
