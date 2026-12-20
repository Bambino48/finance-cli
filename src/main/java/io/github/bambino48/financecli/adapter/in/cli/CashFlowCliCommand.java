package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCashFlow;
import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.CashFlowTotals;
import io.github.bambino48.financecli.application.port.in.ReadCashFlowUseCase;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "cash-flow", description = "Report external income, expenses and net flow by currency.")
final class CashFlowCliCommand implements Callable<Integer> {
    private final ReadCashFlowUseCase cashFlow;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--from", required = true, description = "First financial date, inclusive (YYYY-MM-DD).")
    private LocalDate from;

    @Option(names = "--to", required = true, description = "Last financial date, inclusive (YYYY-MM-DD).")
    private LocalDate to;

    CashFlowCliCommand() {
        this(CashFlowCliCommand::readFromConfiguredDatabase);
    }

    CashFlowCliCommand(ReadCashFlowUseCase cashFlow) {
        this.cashFlow = cashFlow;
    }

    @Override
    public Integer call() {
        var totals = cashFlow.read(new CashFlowQuery(from, to));
        var out = spec.commandLine().getOut();
        out.printf(Locale.ROOT, "Cash flow: %s to %s%n", from, to);
        printTotals(out, totals);
        return 0;
    }

    static List<CashFlowTotals> readFromConfiguredDatabase(CashFlowQuery query) {
        return new PostgreSqlCashFlow(AccountCommands.dataSource(System.getenv())).read(query);
    }

    static void printTotals(PrintWriter out, List<CashFlowTotals> totals) {
        if (totals.isEmpty()) {
            out.println("No external transactions in this period.");
            return;
        }
        out.println("Currency\tIncome\tExpenses\tNet");
        for (var total : totals) {
            out.printf(
                    Locale.ROOT,
                    "%s\t%s\t%s\t%s%n",
                    total.income().currency().getCurrencyCode(),
                    total.income().amount().toPlainString(),
                    total.expenses().amount().toPlainString(),
                    total.net().amount().toPlainString());
        }
    }
}
