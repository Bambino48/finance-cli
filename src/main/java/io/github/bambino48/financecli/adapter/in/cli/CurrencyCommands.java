package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.domain.model.ExchangeRate;
import io.github.bambino48.financecli.domain.model.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.Currency;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

final class CurrencyCommands {
    private CurrencyCommands() {}

    abstract static class Action implements Callable<Integer> {
        @Spec
        CommandSpec spec;

        @Option(
                names = {"-h", "--help"},
                usageHelp = true,
                description = "Show this help message and exit.")
        boolean help;
    }

    @Command(name = "list", description = "List ISO currency codes and their monetary precision.")
    static final class ListCurrencies extends Action {
        @Override
        public Integer call() {
            var out = spec.commandLine().getOut();
            out.println("Currency\tFraction digits");
            Currency.getAvailableCurrencies().stream()
                    .filter(currency -> currency.getDefaultFractionDigits() >= 0)
                    .sorted(Comparator.comparing(Currency::getCurrencyCode))
                    .forEach(currency ->
                            out.printf("%s\t%d%n", currency.getCurrencyCode(), currency.getDefaultFractionDigits()));
            return 0;
        }
    }

    @Command(name = "convert", description = "Preview a conversion with an explicit exchange rate and rounding mode.")
    static final class Convert extends Action {
        @Option(names = "--from", required = true, description = "Source currency code.")
        String from;

        @Option(names = "--to", required = true, description = "Target currency code.")
        String to;

        @Option(names = "--amount", required = true, description = "Exact amount in the source currency.")
        String amount;

        @Option(names = "--rate", required = true, description = "Target units per source unit.")
        String rate;

        @Option(names = "--rounding", required = true, description = "Java rounding mode, such as HALF_EVEN.")
        RoundingMode rounding;

        @Override
        public Integer call() {
            var source = CurrencySettings.parse(from);
            var target = CurrencySettings.parse(to);
            var quote = new ExchangeRate(source, target, decimal(rate));
            Money converted;
            try {
                converted = quote.convert(new Money(decimal(amount), source), rounding);
            } catch (ArithmeticException exception) {
                throw new CliErrors.InputException("Conversion requires rounding in the target currency.");
            }
            spec.commandLine().getOut().printf("%s %s%n", converted.amount().toPlainString(), target.getCurrencyCode());
            return 0;
        }

        private static BigDecimal decimal(String value) {
            if (value.length() > 64 || !value.matches("-?[0-9]+(?:\\.[0-9]+)?")) {
                throw new CliErrors.InputException("Use a plain decimal of at most 64 characters.");
            }
            return new BigDecimal(value);
        }
    }
}
