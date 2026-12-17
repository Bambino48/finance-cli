package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransferResult;

/** Atomic persistence boundary for financial history and materialized account balances. */
public interface FinancialUnitOfWork {

    /**
     * Commits one external transaction and its account state together if the expected version is current.
     *
     * <p>A conflict, including a duplicate history identifier, leaves both history and account state unchanged.
     */
    PersistenceCommitResult recordExternalTransaction(
            Transaction transaction, VersionedAccount expectedAccount, Account updatedAccount);

    /**
     * Commits transfer evidence and both account states together if both expected versions are current.
     *
     * <p>A conflict, including a duplicate transfer identifier, leaves the evidence and both accounts unchanged.
     */
    PersistenceCommitResult recordTransfer(
            TransferResult transfer, VersionedAccount expectedSource, VersionedAccount expectedDestination);
}
