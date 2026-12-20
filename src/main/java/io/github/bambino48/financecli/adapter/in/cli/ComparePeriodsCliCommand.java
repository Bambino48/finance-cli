package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCashFlow;
import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.CompareCashFlowUseCase;
import io.github.bambino48.financecli.domain.model.Money;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "compare", description = "Compare cash flow between two inclusive financial periods.")
final class ComparePeriodsCliCommand implements Callable<Integer> {
    private final CompareCashFlowUseCase cashFlow;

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

    @Option(names = "--from", required = true, description = "Comparison start (YYYY-MM-DD).")
    private LocalDate from;

    @Option(names = "--to", required = true, description = "Comparison end (YYYY-MM-DD).")
    private LocalDate to;

    ComparePeriodsCliCommand() {
        this((baseline, comparison) ->
                new PostgreSqlCashFlow(AccountCommands.dataSource(System.getenv())).compare(baseline, comparison));
    }

    ComparePeriodsCliCommand(CompareCashFlowUseCase cashFlow) {
        this.cashFlow = cashFlow;
    }

    @Override
    public Integer call() {
        var totals = cashFlow.compare(new CashFlowQuery(baselineFrom, baselineTo), new CashFlowQuery(from, to));
        var out = spec.commandLine().getOut();
        out.printf(Locale.ROOT, "Baseline: %s to %s%nComparison: %s to %s%n", baselineFrom, baselineTo, from, to);
        if (totals.isEmpty()) {
            out.println("No external transactions in either period.");
            return 0;
        }
        out.println("Currency\tMetric\tBaseline\tComparison\tChange");
        for (var total : totals) {
            var baseline = total.baseline();
            var comparison = total.comparison();
            var change = total.change();
            print(out, "Income", baseline.income(), comparison.income(), change.income());
            print(out, "Expenses", baseline.expenses(), comparison.expenses(), change.expenses());
            print(out, "Net", baseline.net(), comparison.net(), change.net());
        }
        return 0;
    }

    private static void print(PrintWriter out, String metric, Money baseline, Money comparison, Money change) {
        out.printf(
                Locale.ROOT,
                "%s\t%s\t%s\t%s\t%s%n",
                baseline.currency().getCurrencyCode(),
                metric,
                baseline.amount().toPlainString(),
                comparison.amount().toPlainString(),
                change.amount().toPlainString());
    }
}
