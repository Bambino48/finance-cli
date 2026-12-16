package io.github.bambino48.financecli.domain.model;

import java.util.Objects;

/** An immutable income or expense category. */
public record Category(CategoryId id, CategoryName name, CategoryType type) {

    public Category {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(type, "type must not be null");
    }
}
