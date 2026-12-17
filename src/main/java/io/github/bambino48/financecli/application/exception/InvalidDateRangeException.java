package io.github.bambino48.financecli.application.exception;

/** Raised when an inclusive query range ends before it starts. */
public final class InvalidDateRangeException extends IllegalArgumentException {

    public InvalidDateRangeException() {
        super("from date must not be after to date");
    }
}
