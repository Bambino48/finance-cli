package io.github.bambino48.financecli.application.port.in;

/** Bounded page request for deterministic account listing. */
public record ListAccountsQuery(int offset, int limit) {

    public static final int MAX_LIMIT = 200;

    public ListAccountsQuery {
        if (offset < 0) {
            throw new IllegalArgumentException("offset must not be negative");
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be between 1 and 200");
        }
    }
}
