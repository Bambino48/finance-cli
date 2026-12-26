package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.service.ForecastCashFlowService;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "forecast", description = "Project cash flow using the average daily rate over a baseline period.")
final class ForecastCliCommand implements Callable<Integer> {
    private final ForecastCashFlowService forecast;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--baseline-from", required = true, description = "Baseline start (YYYY-MM-DD).")
    private LocalDate baselineFrom;

    @Option(names = "--baseline-to", required = true, description = "Baseline end (YYYY-MM-DD).")
    private LocalDate baselineTo;

    @Option(names = "--from", required = true, description = "Forecast start after the baseline (YYYY-MM-DD).")
    private LocalDate from;

    @Option(names = "--to", required = true, description = "Forecast end (YYYY-MM-DD).")
    private LocalDate to;

    ForecastCliCommand(ForecastCashFlowService forecast) {
        this.forecast = forecast;
    }

    @Override
    public Integer call() {
        var totals = forecast.forecast(new CashFlowQuery(baselineFrom, baselineTo), new CashFlowQuery(from, to));
        var out = spec.commandLine().getOut();
        out.printf(Locale.ROOT, "Baseline: %s to %s%nForecast: %s to %s%n", baselineFrom, baselineTo, from, to);
        if (totals.isEmpty()) {
            out.println("No external transactions in the baseline period.");
        } else {
            CashFlowCliCommand.printTotals(out, totals);
        }
        return 0;
    }
}
