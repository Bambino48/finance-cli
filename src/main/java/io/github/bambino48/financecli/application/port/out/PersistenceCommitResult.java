package io.github.bambino48.financecli.application.port.out;

/** Outcome of an optimistic atomic persistence attempt. */
public enum PersistenceCommitResult {
    COMMITTED,
    CONFLICT
}
