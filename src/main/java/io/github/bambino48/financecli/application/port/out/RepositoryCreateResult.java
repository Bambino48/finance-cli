package io.github.bambino48.financecli.application.port.out;

/** Outcome of an atomic immutable-resource creation attempt. */
public enum RepositoryCreateResult {
    CREATED,
    IDENTIFIER_CONFLICT,
    NAME_CONFLICT
}
