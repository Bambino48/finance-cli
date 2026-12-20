package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.ReadCashFlowUseCase;
import java.time.YearMonth;
import java.util.Locale;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "monthly", description = "Summarize posted income, expenses and net flow for a calendar month.")
final class MonthlyReportCliCommand implements Callable<Integer> {
    private final ReadCashFlowUseCase cashFlow;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--month", required = true, description = "Calendar month to report (YYYY-MM).")
    private YearMonth month;

    MonthlyReportCliCommand() {
        this(CashFlowCliCommand::readFromConfiguredDatabase);
    }

    MonthlyReportCliCommand(ReadCashFlowUseCase cashFlow) {
        this.cashFlow = cashFlow;
    }

    @Override
    public Integer call() {
        var query = new CashFlowQuery(month.atDay(1), month.atEndOfMonth());
        var totals = cashFlow.read(query);
        var out = spec.commandLine().getOut();
        out.printf(Locale.ROOT, "Monthly financial report: %s (%s to %s)%n", month, query.from(), query.to());
        CashFlowCliCommand.printTotals(out, totals);
        return 0;
    }
}
