package io.github.bambino48.financecli.application.exception;

/** Raised when normalized category-name uniqueness within a type rejects creation. */
public final class CategoryAlreadyExistsException extends IllegalStateException {

    public CategoryAlreadyExistsException() {
        super("A category with the requested name and type already exists");
    }
}
