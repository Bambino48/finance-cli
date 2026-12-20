package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.ReadCashFlowUseCase;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "annual", description = "Summarize posted income, expenses and net flow for a calendar year.")
final class AnnualReportCliCommand implements Callable<Integer> {
    private final ReadCashFlowUseCase cashFlow;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--year", required = true, description = "Calendar year to report (1 to 9999).")
    private int year;

    AnnualReportCliCommand() {
        this(CashFlowCliCommand::readFromConfiguredDatabase);
    }

    AnnualReportCliCommand(ReadCashFlowUseCase cashFlow) {
        this.cashFlow = cashFlow;
    }

    @Override
    public Integer call() {
        if (year < 1 || year > 9999) {
            throw new CliErrors.InputException("The report year must be between 1 and 9999.");
        }
        var query = new CashFlowQuery(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
        var totals = cashFlow.read(query);
        var out = spec.commandLine().getOut();
        out.printf(Locale.ROOT, "Annual financial report: %04d (%s to %s)%n", year, query.from(), query.to());
        CashFlowCliCommand.printTotals(out, totals);
        return 0;
    }
}
