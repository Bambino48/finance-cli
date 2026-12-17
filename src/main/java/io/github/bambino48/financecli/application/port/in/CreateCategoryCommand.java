package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import java.util.Objects;

/** Validated input for category creation. */
public record CreateCategoryCommand(CategoryName name, CategoryType type) {

    public CreateCategoryCommand {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(type, "type must not be null");
    }
}
