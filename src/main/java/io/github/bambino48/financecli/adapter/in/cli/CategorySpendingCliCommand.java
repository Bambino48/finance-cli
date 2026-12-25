package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.OutputText;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCategorySpending;
import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.ReadCategorySpendingUseCase;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "expenses-by-category", description = "Rank posted expenses by category within each currency.")
final class CategorySpendingCliCommand implements Callable<Integer> {
    private final ReadCategorySpendingUseCase spending;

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

    CategorySpendingCliCommand() {
        this(period -> new PostgreSqlCategorySpending(AccountCommands.dataSource(System.getenv())).read(period));
    }

    CategorySpendingCliCommand(ReadCategorySpendingUseCase spending) {
        this.spending = spending;
    }

    @Override
    public Integer call() {
        var totals = spending.read(new CashFlowQuery(from, to));
        var out = spec.commandLine().getOut();
        out.printf(Locale.ROOT, "Expenses by category: %s to %s%n", from, to);
        if (totals.isEmpty()) {
            out.println("No expenses in this period.");
            return 0;
        }
        out.println("Currency\tCategory\tExpenses");
        for (var row : totals) {
            out.printf(
                    Locale.ROOT,
                    "%s\t%s\t%s%n",
                    row.total().currency().getCurrencyCode(),
                    OutputText.replaceControls(row.category(), '?'),
                    row.total().amount().toPlainString());
        }
        return 0;
    }
}
