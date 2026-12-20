package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.InvalidDomainNameException;
import java.util.Objects;

/** An immutable savings objective with an exact target in one currency. */
public record SavingsGoal(SavingsGoalId id, String name, Money target) {
    private static final int MAX_NAME_CODE_POINTS = 100;

    public SavingsGoal {
        Objects.requireNonNull(id, "id must not be null");
        name = validateName(name);
        Objects.requireNonNull(target, "target must not be null");
        if (!target.isPositive()) {
            throw new IllegalArgumentException("A savings goal target must be positive");
        }
    }

    private static String validateName(String value) {
        String name = Objects.requireNonNull(value, "name must not be null").strip();
        if (name.isEmpty()) {
            throw new InvalidDomainNameException("savings goal", "must not be blank");
        }
        if (name.codePointCount(0, name.length()) > MAX_NAME_CODE_POINTS) {
            throw new InvalidDomainNameException("savings goal", "must contain at most 100 Unicode characters");
        }
        if (name.codePoints().anyMatch(Character::isISOControl)) {
            throw new InvalidDomainNameException("savings goal", "must not contain control characters");
        }
        return name;
    }

    @Override
    public String toString() {
        return "SavingsGoal[id=%s]".formatted(id);
    }
}
