package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.Money;

/** Posted expenses for one category in one currency. */
public record CategorySpending(String category, Money total) {}
