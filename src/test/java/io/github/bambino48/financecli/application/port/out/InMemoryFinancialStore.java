package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.application.port.in.ListAccountsQuery;
import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.Transfer;
import io.github.bambino48.financecli.domain.model.TransferResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Test-only reference adapter for persistence-port contract verification. */
public final class InMemoryFinancialStore
        implements AccountRepository,
                CategoryRepository,
                FinancialUnitOfWork,
                AccountQueryRepository,
                TransactionQueryRepository {

    private static final Comparator<Account> ACCOUNT_ORDER = Comparator.comparing(
                    (Account account) -> account.name().normalizedKey())
            .thenComparing(account -> account.id().value());
    private static final Comparator<TransactionView> NEWEST_FIRST = Comparator.comparing(
                    TransactionView::occurredOn, Comparator.reverseOrder())
            .thenComparing(TransactionView::recordedAt, Comparator.reverseOrder());

    private final Map<AccountId, VersionedAccount> accounts = new HashMap<>();
    private final Map<CategoryId, Category> categories = new HashMap<>();
    private final List<Transaction> transactions = new ArrayList<>();
    private final List<Transfer> transfers = new ArrayList<>();

    @Override
    public synchronized Optional<VersionedAccount> findById(AccountId id) {
        return Optional.ofNullable(accounts.get(Objects.requireNonNull(id, "id must not be null")));
    }

    @Override
    public synchronized RepositoryCreateResult addIfNameAvailable(Account account) {
        Objects.requireNonNull(account, "account must not be null");
        if (accounts.containsKey(account.id())) {
            return RepositoryCreateResult.IDENTIFIER_CONFLICT;
        }
        boolean nameUnavailable = accounts.values().stream()
                .map(VersionedAccount::account)
                .anyMatch(existing ->
                        existing.name().normalizedKey().equals(account.name().normalizedKey()));
        if (nameUnavailable) {
            return RepositoryCreateResult.NAME_CONFLICT;
        }
        accounts.put(account.id(), new VersionedAccount(account, 0));
        return RepositoryCreateResult.CREATED;
    }

    @Override
    public synchronized Optional<Category> findById(CategoryId id) {
        return Optional.ofNullable(categories.get(Objects.requireNonNull(id, "id must not be null")));
    }

    @Override
    public synchronized RepositoryCreateResult addIfNameAvailable(Category category) {
        Objects.requireNonNull(category, "category must not be null");
        if (categories.containsKey(category.id())) {
            return RepositoryCreateResult.IDENTIFIER_CONFLICT;
        }
        boolean nameUnavailable = categories.values().stream()
                .anyMatch(existing -> existing.type() == category.type()
                        && existing.name()
                                .normalizedKey()
                                .equals(category.name().normalizedKey()));
        if (nameUnavailable) {
            return RepositoryCreateResult.NAME_CONFLICT;
        }
        categories.put(category.id(), category);
        return RepositoryCreateResult.CREATED;
    }

    @Override
    public synchronized PersistenceCommitResult recordExternalTransaction(
            Transaction transaction, VersionedAccount expectedAccount, Account updatedAccount) {
        Objects.requireNonNull(transaction, "transaction must not be null");
        Objects.requireNonNull(expectedAccount, "expectedAccount must not be null");
        Objects.requireNonNull(updatedAccount, "updatedAccount must not be null");
        if (!transaction.accountId().equals(expectedAccount.account().id())
                || !updatedAccount.id().equals(expectedAccount.account().id())) {
            throw new IllegalArgumentException("transaction and updated account must match the expected account");
        }

        VersionedAccount current = accounts.get(expectedAccount.account().id());
        if (!expectedAccount.equals(current)
                || transactions.stream().anyMatch(item -> item.id().equals(transaction.id()))) {
            return PersistenceCommitResult.CONFLICT;
        }

        VersionedAccount committed = new VersionedAccount(updatedAccount, Math.incrementExact(current.version()));
        accounts.put(updatedAccount.id(), committed);
        transactions.add(transaction);
        return PersistenceCommitResult.COMMITTED;
    }

    @Override
    public synchronized PersistenceCommitResult recordTransfer(
            TransferResult transfer, VersionedAccount expectedSource, VersionedAccount expectedDestination) {
        Objects.requireNonNull(transfer, "transfer must not be null");
        Objects.requireNonNull(expectedSource, "expectedSource must not be null");
        Objects.requireNonNull(expectedDestination, "expectedDestination must not be null");
        requireMatchingTransferAccounts(transfer, expectedSource, expectedDestination);

        VersionedAccount currentSource = accounts.get(expectedSource.account().id());
        VersionedAccount currentDestination =
                accounts.get(expectedDestination.account().id());
        boolean conflict = !expectedSource.equals(currentSource)
                || !expectedDestination.equals(currentDestination)
                || transfers.stream()
                        .anyMatch(item -> item.id().equals(transfer.transfer().id()));
        if (conflict) {
            return PersistenceCommitResult.CONFLICT;
        }

        VersionedAccount committedSource =
                new VersionedAccount(transfer.source(), Math.incrementExact(currentSource.version()));
        VersionedAccount committedDestination =
                new VersionedAccount(transfer.destination(), Math.incrementExact(currentDestination.version()));
        accounts.put(transfer.source().id(), committedSource);
        accounts.put(transfer.destination().id(), committedDestination);
        transfers.add(transfer.transfer());
        return PersistenceCommitResult.COMMITTED;
    }

    @Override
    public synchronized List<Account> findAccounts(ListAccountsQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        return accounts.values().stream()
                .map(VersionedAccount::account)
                .sorted(ACCOUNT_ORDER)
                .skip(query.offset())
                .limit(query.limit())
                .toList();
    }

    @Override
    public synchronized List<TransactionView> searchTransactions(SearchTransactionsQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        List<TransactionView> history = new ArrayList<>();
        transactions.stream().map(TransactionView::external).forEach(history::add);
        transfers.stream().forEach(transfer -> {
            if (transfer.sourceAccountId().equals(query.accountId())) {
                history.add(TransactionView.transferOut(transfer));
            }
            if (transfer.destinationAccountId().equals(query.accountId())) {
                history.add(TransactionView.transferIn(transfer));
            }
        });
        return history.stream()
                .filter(query::includes)
                .sorted(transactionOrder(query))
                .skip(query.offset())
                .limit(query.limit())
                .toList();
    }

    private static Comparator<TransactionView> transactionOrder(SearchTransactionsQuery query) {
        Comparator<TransactionView> amount =
                Comparator.comparing(entry -> entry.amount().amount());
        Comparator<TransactionView> primary = switch (query.sort()) {
            case DATE_DESC -> NEWEST_FIRST;
            case DATE_ASC -> NEWEST_FIRST.reversed();
            case AMOUNT_DESC -> amount.reversed().thenComparing(NEWEST_FIRST);
            case AMOUNT_ASC -> amount.thenComparing(NEWEST_FIRST);
        };
        return primary.thenComparing(entry -> entry.id().toString())
                .thenComparing(entry -> entry.kind().name());
    }

    public synchronized List<Transaction> transactions() {
        return List.copyOf(transactions);
    }

    public synchronized List<Transfer> transfers() {
        return List.copyOf(transfers);
    }

    private static void requireMatchingTransferAccounts(
            TransferResult transfer, VersionedAccount expectedSource, VersionedAccount expectedDestination) {
        boolean mismatch =
                !transfer.source().id().equals(expectedSource.account().id())
                        || !transfer.destination()
                                .id()
                                .equals(expectedDestination.account().id())
                        || !transfer.transfer()
                                .sourceAccountId()
                                .equals(expectedSource.account().id())
                        || !transfer.transfer()
                                .destinationAccountId()
                                .equals(expectedDestination.account().id());
        if (mismatch) {
            throw new IllegalArgumentException("transfer account effects must match both expected accounts");
        }
    }
}
