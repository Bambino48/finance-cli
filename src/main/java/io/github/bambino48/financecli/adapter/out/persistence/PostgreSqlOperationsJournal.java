package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.JournalEntry;
import io.github.bambino48.financecli.domain.model.LedgerAccount;
import io.github.bambino48.financecli.domain.model.LedgerEntry;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.PostingAmount;
import io.github.bambino48.financecli.domain.model.PostingAmount.Side;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/** Projects the immutable operation history into balanced entries in one PostgreSQL snapshot. */
public final class PostgreSqlOperationsJournal {
    private static final String ORIGINALS = """
                SELECT id, 'EXTERNAL' AS origin, account_id, category_id AS counterpart_id,
                    transaction_kind, amount_minor, currency_code, currency_fraction_digits,
                    occurred_on, recorded_at, description, NULL::bigint AS credited_amount_minor,
                    NULL::char(3) AS credited_currency_code, NULL::smallint AS credited_fraction_digits
                FROM external_transactions
                UNION ALL
                SELECT id, 'TRANSFER', source_account_id, destination_account_id, NULL,
                    amount_minor, currency_code, currency_fraction_digits, occurred_on, recorded_at, description,
                    credited_amount_minor, credited_currency_code, credited_fraction_digits
                FROM transfers
            """;
    static final String OPERATIONS = """
            WITH originals AS (%s)
            SELECT * FROM (
                SELECT originals.*, NULL::uuid AS reverses_id FROM originals
                UNION ALL
                SELECT r.id, o.origin, o.account_id, o.counterpart_id, o.transaction_kind,
                    o.amount_minor, o.currency_code, o.currency_fraction_digits,
                    o.occurred_on, r.recorded_at, r.reason,
                    o.credited_amount_minor, o.credited_currency_code, o.credited_fraction_digits, o.id
                FROM operation_reversals r JOIN originals o ON
                    (o.origin = 'EXTERNAL' AND o.id = r.external_id)
                    OR (o.origin = 'TRANSFER' AND o.id = r.transfer_id)
            ) operations
            """.formatted(ORIGINALS);
    private static final String PAGE = OPERATIONS + """
            ORDER BY occurred_on DESC, recorded_at DESC, origin, id
            LIMIT ? OFFSET ?
            """;
    private static final String FIND_ORIGINAL = """
            SELECT originals.*, NULL::uuid AS reverses_id
            FROM (%s) originals WHERE origin = ? AND id = ?
            """.formatted(ORIGINALS);
    private final DataSource source;
    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    public PostgreSqlOperationsJournal(DataSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    Optional<Operation> findOriginal(Connection connection, Origin origin, UUID id) throws SQLException {
        try (var statement = connection.prepareStatement(FIND_ORIGINAL)) {
            statement.setString(1, origin.name());
            statement.setObject(2, id);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readOperation(rows)) : Optional.empty();
            }
        }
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
        var amount = codec.decode(row.getLong("amount_minor"), currency, row.getInt("currency_fraction_digits"));
        var lines = origin == Origin.TRANSFER
                ? transferLines(row, asset, counterpartId, amount)
                : externalLines(row, asset, counterpartId, amount);
        var description = Objects.toString(row.getString("description"), "");
        var reversesId = row.getObject("reverses_id", UUID.class);
        return new Operation(
                origin,
                new JournalEntry(
                        row.getObject("id", UUID.class),
                        row.getObject("occurred_on", LocalDate.class),
                        row.getTimestamp("recorded_at").toInstant(),
                        new TransactionDescription(description),
                        reversesId == null ? lines : reverseLines(lines)),
                reversesId);
    }

    private List<LedgerEntry> transferLines(
            ResultSet row, LedgerAccount.Asset sourceAsset, UUID destinationId, Money debited) throws SQLException {
        var currency =
                Currency.getInstance(row.getString("credited_currency_code").strip());
        var destination = new LedgerAccount.Asset(new AccountId(destinationId), currency);
        var credited =
                codec.decode(row.getLong("credited_amount_minor"), currency, row.getInt("credited_fraction_digits"));
        if (currency.equals(debited.currency())) {
            return List.of(line(destination, Side.DEBIT, credited), line(sourceAsset, Side.CREDIT, debited));
        }
        return List.of(
                line(sourceAsset, Side.CREDIT, debited),
                line(new LedgerAccount.CurrencyClearing(debited.currency()), Side.DEBIT, debited),
                line(destination, Side.DEBIT, credited),
                line(new LedgerAccount.CurrencyClearing(currency), Side.CREDIT, credited));
    }

    private static List<LedgerEntry> externalLines(
            ResultSet row, LedgerAccount.Asset asset, UUID categoryId, Money amount) throws SQLException {
        var kind = TransactionKind.valueOf(row.getString("transaction_kind"));
        var nominal =
                new LedgerAccount.Nominal(new CategoryId(categoryId), kind.requiredCategoryType(), amount.currency());
        return kind == TransactionKind.INCOME
                ? List.of(line(asset, Side.DEBIT, amount), line(nominal, Side.CREDIT, amount))
                : List.of(line(nominal, Side.DEBIT, amount), line(asset, Side.CREDIT, amount));
    }

    private static LedgerEntry line(LedgerAccount account, Side side, Money amount) {
        return new LedgerEntry(account, new PostingAmount(side, amount));
    }

    static List<LedgerEntry> reverseLines(List<LedgerEntry> lines) {
        return lines.stream()
                .map(line -> new LedgerEntry(
                        line.account(),
                        new PostingAmount(
                                line.posting().side() == PostingAmount.Side.DEBIT
                                        ? PostingAmount.Side.CREDIT
                                        : PostingAmount.Side.DEBIT,
                                line.posting().amount())))
                .toList();
    }

    public enum Origin {
        EXTERNAL,
        TRANSFER
    }

    /** The origin and entry ID together identify the operation across the two history tables. */
    public record Operation(Origin origin, JournalEntry entry, UUID reversesId) {}
}
