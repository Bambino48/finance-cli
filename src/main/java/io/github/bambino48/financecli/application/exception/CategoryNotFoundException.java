package io.github.bambino48.financecli.application.exception;

/** Raised when a requested category is unavailable. */
public final class CategoryNotFoundException extends IllegalArgumentException {

    public CategoryNotFoundException() {
        super("The requested category was not found");
    }
}
