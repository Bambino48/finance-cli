package io.github.bambino48.financecli.application.exception;

/** Raised when a CSV batch contains a transaction matching active account history. */
public final class DuplicateTransactionException extends RuntimeException {}
