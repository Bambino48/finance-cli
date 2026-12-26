package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.domain.model.Transaction;
import java.util.List;

/** Commits ordered postings and the updated balance together, or leaves both unchanged. */
@FunctionalInterface
public interface TransactionBatchWriter {
    PersistenceCommitResult recordExternalBatch(VersionedAccount expected, List<Transaction> transactions);
}
