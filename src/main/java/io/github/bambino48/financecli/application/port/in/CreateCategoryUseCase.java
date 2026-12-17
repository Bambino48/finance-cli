package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.Category;

/** Creates one immutable income or expense category. */
@FunctionalInterface
public interface CreateCategoryUseCase {

    Category create(CreateCategoryCommand command);
}
