package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Map;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class CurrencyCommandsTest {
    @Test
    void resolvesExplicitConfiguredAndFallbackCurrencies() {
        var env = Map.of("FINANCECLI_DEFAULT_CURRENCY", " gbp ");
        assertThat(CurrencySettings.resolve(null, env).getCurrencyCode()).isEqualTo("GBP");
        assertThat(CurrencySettings.resolve("USD", env).getCurrencyCode()).isEqualTo("USD");
        assertThat(CurrencySettings.resolve(null, Map.of()).getCurrencyCode()).isEqualTo("XOF");
        assertThatIllegalArgumentException().isThrownBy(() -> CurrencySettings.parse("XXX"));
    }

    @Test
    void listsCurrenciesWithTheirOwnPrecision() {
        var output = new StringWriter();
        var command = new CommandLine(new CurrencyCommands.ListCurrencies()).setOut(new PrintWriter(output));
        assertThat(command.execute()).isZero();
        assertThat(output.toString().lines())
                .contains("XOF\t0", "KWD\t3", "USD\t2", "EUR\t2", "GBP\t2")
                .doesNotContain("XXX\t-1");
    }

    @Test
    void convertsUsingExplicitRateAndRounding() {
        var output = new StringWriter();
        var errors = new StringWriter();
        var command = CliErrors.configure(new CommandLine(new CurrencyCommands.Convert()))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
        assertThat(convert(command, "1.00", "1.5", "HALF_EVEN")).isZero();
        assertThat(output.toString().strip()).isEqualTo("2 XOF");
        assertThat(convert(command, "1.00", "1.5", "UNNECESSARY")).isEqualTo(2);
        assertThat(convert(command, "1.001", "1", "HALF_UP")).isEqualTo(2);
        assertThat(convert(command, "1.00", "1e3", "HALF_UP")).isEqualTo(2);
        assertThat(convert(command, "1.00", "0", "HALF_UP")).isEqualTo(2);
        assertThat(errors.toString()).contains("requires rounding");
    }

    private static int convert(CommandLine command, String amount, String rate, String rounding) {
        return command.execute(
                "--from", "USD", "--to", "XOF", "--amount", amount, "--rate", rate, "--rounding", rounding);
    }
}
