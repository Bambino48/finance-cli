package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.InvalidDomainNameException;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Objects;

/** Validated account display name with a stable key for uniqueness checks. */
public record AccountName(String value) {

    private static final int MAX_CODE_POINTS = 100;

    public AccountName {
        value = validate(value);
    }

    public String normalizedKey() {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    @Override
    public String toString() {
        return "AccountName[redacted]";
    }

    private static String validate(String candidate) {
        Objects.requireNonNull(candidate, "value must not be null");
        String stripped = candidate.strip();
        if (stripped.isEmpty()) {
            throw new InvalidDomainNameException("account", "must not be blank");
        }
        if (stripped.codePointCount(0, stripped.length()) > MAX_CODE_POINTS) {
            throw new InvalidDomainNameException("account", "must contain at most 100 Unicode characters");
        }
        if (stripped.codePoints().anyMatch(Character::isISOControl)) {
            throw new InvalidDomainNameException("account", "must not contain control characters");
        }
        return stripped;
    }
}
