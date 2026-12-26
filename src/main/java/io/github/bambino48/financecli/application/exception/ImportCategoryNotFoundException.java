package io.github.bambino48.financecli.application.exception;

/** The batch refers to a missing category at the given input record. */
public final class ImportCategoryNotFoundException extends RuntimeException {
    private final long recordNumber;

    public ImportCategoryNotFoundException(long recordNumber) {
        this.recordNumber = recordNumber;
    }

    public long recordNumber() {
        return recordNumber;
    }
}
