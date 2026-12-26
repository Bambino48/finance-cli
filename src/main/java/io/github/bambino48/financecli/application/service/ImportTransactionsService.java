package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.exception.ImportCategoryNotFoundException;
import io.github.bambino48.financecli.application.port.out.IdentifierGenerator;
import io.github.bambino48.financecli.application.port.out.PersistenceCommitResult;
import io.github.bambino48.financecli.application.port.out.TransactionBatchWriter;
import io.github.bambino48.financecli.application.port.out.VersionedAccount;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionId;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Resolves and validates an ordered batch before requesting a single atomic write. */
public final class ImportTransactionsService {
    private final Function<AccountName, Optional<VersionedAccount>> accounts;
    private final BiFunction<CategoryName, CategoryType, Optional<Category>> categories;
    private final TransactionBatchWriter batchWriter;
    private final IdentifierGenerator<TransactionId> ids;
    private final Clock clock;

    public ImportTransactionsService(
            Function<AccountName, Optional<VersionedAccount>> accounts,
            BiFunction<CategoryName, CategoryType, Optional<Category>> categories,
            TransactionBatchWriter batchWriter,
            IdentifierGenerator<TransactionId> ids,
            Clock clock) {
        this.accounts = accounts;
        this.categories = categories;
        this.batchWriter = batchWriter;
        this.ids = ids;
        this.clock = clock;
    }

    public int importBatch(AccountName name, List<Row> rows) {
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("An import batch must contain at least one transaction");
        }
        var expected = accounts.apply(name).orElseThrow(AccountNotFoundException::new);
        var accountId = expected.account().id();
        var recordedAt = clock.instant();
        var transactions = new ArrayList<Transaction>(rows.size());
        for (var row : rows) {
            var category = categories
                    .apply(row.category(), row.kind().requiredCategoryType())
                    .orElseThrow(() -> new ImportCategoryNotFoundException(row.number()));
            var id = ids.next();
            transactions.add(
                    switch (row.kind()) {
                        case INCOME ->
                            Transaction.income(
                                    id, accountId, row.amount(), category, row.date(), recordedAt, row.description());
                        case EXPENSE ->
                            Transaction.expense(
                                    id, accountId, row.amount(), category, row.date(), recordedAt, row.description());
                    });
        }
        if (batchWriter.recordExternalBatch(expected, List.copyOf(transactions)) != PersistenceCommitResult.COMMITTED) {
            throw new FinancialCommitConflictException();
        }
        return transactions.size();
    }

    public record Row(
            long number,
            TransactionKind kind,
            CategoryName category,
            Money amount,
            LocalDate date,
            TransactionDescription description) {}
}
