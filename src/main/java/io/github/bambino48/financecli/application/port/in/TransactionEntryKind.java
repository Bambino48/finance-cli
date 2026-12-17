package io.github.bambino48.financecli.application.port.in;

/** Read-model classification that keeps internal transfers outside external cash flow. */
public enum TransactionEntryKind {
    INCOME,
    EXPENSE,
    TRANSFER_IN,
    TRANSFER_OUT
}
