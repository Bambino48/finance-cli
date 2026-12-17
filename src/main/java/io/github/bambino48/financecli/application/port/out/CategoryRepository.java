package io.github.bambino48.financecli.application.port.out;

import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import java.util.Optional;

/** Persistence boundary for immutable category creation and loading. */
public interface CategoryRepository {

    Optional<Category> findById(CategoryId id);

    /**
     * Atomically adds a category when its identifier and normalized name-within-type are available.
     *
     * @return a precise creation outcome; every conflict leaves the repository unchanged
     */
    RepositoryCreateResult addIfNameAvailable(Category category);
}
