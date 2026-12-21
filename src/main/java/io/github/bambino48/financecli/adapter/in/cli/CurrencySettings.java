package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.domain.model.Money;
import java.util.Currency;
import java.util.Locale;
import java.util.Map;

final class CurrencySettings {
    private CurrencySettings() {}

    static Currency resolve(String explicit, Map<String, String> environment) {
        return parse(explicit == null ? environment.getOrDefault("FINANCECLI_DEFAULT_CURRENCY", "XOF") : explicit);
    }

    static Currency parse(String code) {
        var currency = Currency.getInstance(code.strip().toUpperCase(Locale.ROOT));
        return Money.zero(currency).currency();
    }
}
