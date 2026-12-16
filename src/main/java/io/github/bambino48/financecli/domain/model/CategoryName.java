package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.InvalidDomainNameException;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Objects;

/** Validated category display name with a stable key for uniqueness checks. */
public record CategoryName(String value) {

    private static final int MAX_CODE_POINTS = 80;

    public CategoryName {
        value = validate(value);
    }

    public String normalizedKey() {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    @Override
    public String toString() {
        return "CategoryName[redacted]";
    }

    private static String validate(String candidate) {
        Objects.requireNonNull(candidate, "value must not be null");
        String stripped = candidate.strip();
        if (stripped.isEmpty()) {
            throw new InvalidDomainNameException("category", "must not be blank");
        }
        if (stripped.codePointCount(0, stripped.length()) > MAX_CODE_POINTS) {
            throw new InvalidDomainNameException("category", "must contain at most 80 Unicode characters");
        }
        if (stripped.codePoints().anyMatch(Character::isISOControl)) {
            throw new InvalidDomainNameException("category", "must not contain control characters");
        }
        return stripped;
    }
}
