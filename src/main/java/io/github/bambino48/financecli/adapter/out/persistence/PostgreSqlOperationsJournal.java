package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.JournalEntry;
import io.github.bambino48.financecli.domain.model.LedgerAccount;
import io.github.bambino48.financecli.domain.model.LedgerEntry;
import io.github.bambino48.financecli.domain.model.PostingAmount;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.sql.DataSource;

/** Projects the immutable operation history into balanced entries in one PostgreSQL snapshot. */
public final class PostgreSqlOperationsJournal {
    private static final String PAGE = """
            SELECT * FROM (
                SELECT id, 'EXTERNAL' AS origin, account_id, category_id AS counterpart_id,
                    transaction_kind, amount_minor, currency_code, currency_fraction_digits,
                    occurred_on, recorded_at, description
                FROM external_transactions
                UNION ALL
                SELECT id, 'TRANSFER', source_account_id, destination_account_id, NULL,
                    amount_minor, currency_code, currency_fraction_digits, occurred_on, recorded_at, description
                FROM transfers
            ) operations
            ORDER BY occurred_on DESC, recorded_at DESC, origin, id
            LIMIT ? OFFSET ?
            """;
    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlOperationsJournal(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    public List<Operation> list(int offset, int limit) {
        if (offset < 0 || limit < 1 || limit > 200) {
            throw new IllegalArgumentException("Use a nonnegative offset and a limit from 1 to 200");
        }
        var operations = new ArrayList<Operation>();
        try (var connection = source.getConnection();
                var statement = connection.prepareStatement(PAGE)) {
            statement.setInt(1, limit);
            statement.setInt(2, offset);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    operations.add(readOperation(rows));
                }
            }
            return List.copyOf(operations);
        } catch (SQLException exception) {
            throw new PersistenceAccessException(exception);
        }
    }

    private Operation readOperation(ResultSet row) throws SQLException {
        var origin = Origin.valueOf(row.getString("origin"));
        var currency = Currency.getInstance(row.getString("currency_code").strip());
        var asset = new LedgerAccount.Asset(new AccountId(row.getObject("account_id", UUID.class)), currency);
        var counterpartId = row.getObject("counterpart_id", UUID.class);
        LedgerAccount debit;
        LedgerAccount credit;
        if (origin == Origin.TRANSFER) {
            debit = new LedgerAccount.Asset(new AccountId(counterpartId), currency);
            credit = asset;
        } else {
            var kind = TransactionKind.valueOf(row.getString("transaction_kind"));
            var nominal =
                    new LedgerAccount.Nominal(new CategoryId(counterpartId), kind.requiredCategoryType(), currency);
            debit = kind == TransactionKind.INCOME ? asset : nominal;
            credit = kind == TransactionKind.INCOME ? nominal : asset;
        }
        var amount = codec.decode(row.getLong("amount_minor"), currency, row.getInt("currency_fraction_digits"));
        var description = Objects.toString(row.getString("description"), "");
        return new Operation(
                origin,
                new JournalEntry(
                        row.getObject("id", UUID.class),
                        row.getObject("occurred_on", LocalDate.class),
                        row.getTimestamp("recorded_at").toInstant(),
                        new TransactionDescription(description),
                        List.of(
                                new LedgerEntry(debit, new PostingAmount(PostingAmount.Side.DEBIT, amount)),
                                new LedgerEntry(credit, new PostingAmount(PostingAmount.Side.CREDIT, amount)))));
    }

    public enum Origin {
        EXTERNAL,
        TRANSFER
    }

    /** The origin and entry ID together identify the operation across the two history tables. */
    public record Operation(Origin origin, JournalEntry entry) {}
}
