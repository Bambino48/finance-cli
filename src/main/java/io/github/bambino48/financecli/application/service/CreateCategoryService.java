package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.exception.CategoryAlreadyExistsException;
import io.github.bambino48.financecli.application.exception.GeneratedIdentifierConflictException;
import io.github.bambino48.financecli.application.port.in.CreateCategoryCommand;
import io.github.bambino48.financecli.application.port.in.CreateCategoryUseCase;
import io.github.bambino48.financecli.application.port.out.CategoryRepository;
import io.github.bambino48.financecli.application.port.out.IdentifierGenerator;
import io.github.bambino48.financecli.application.port.out.RepositoryCreateResult;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import java.util.Objects;

/** Application service for atomic immutable category creation. */
public final class CreateCategoryService implements CreateCategoryUseCase {

    private final CategoryRepository categories;
    private final IdentifierGenerator<CategoryId> identifiers;

    public CreateCategoryService(CategoryRepository categories, IdentifierGenerator<CategoryId> identifiers) {
        this.categories = Objects.requireNonNull(categories, "categories must not be null");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers must not be null");
    }

    @Override
    public Category create(CreateCategoryCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        CategoryId id = Objects.requireNonNull(identifiers.next(), "generated category identifier must not be null");
        Category category = new Category(id, command.name(), command.type());
        RepositoryCreateResult result = categories.addIfNameAvailable(category);
        return switch (result) {
            case CREATED -> category;
            case NAME_CONFLICT -> throw new CategoryAlreadyExistsException();
            case IDENTIFIER_CONFLICT -> throw new GeneratedIdentifierConflictException("category");
        };
    }
}
