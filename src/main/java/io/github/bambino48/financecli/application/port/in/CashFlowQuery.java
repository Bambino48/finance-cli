package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.application.exception.InvalidDateRangeException;
import java.time.LocalDate;
import java.util.Objects;

/** Inclusive financial dates for an external cash flow report. */
public record CashFlowQuery(LocalDate from, LocalDate to) {
    public CashFlowQuery {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        if (from.isAfter(to)) {
            throw new InvalidDateRangeException();
        }
    }
}
