package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlFinancialDashboard;
import io.github.bambino48.financecli.application.port.in.ReadFinancialDashboardUseCase;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "dashboard", description = "Show account counts and total balances by currency.")
final class DashboardCliCommand implements Callable<Integer> {
    private final ReadFinancialDashboardUseCase dashboard;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    DashboardCliCommand() {
        this(() -> new PostgreSqlFinancialDashboard(AccountCommands.dataSource(System.getenv())).read());
    }

    DashboardCliCommand(ReadFinancialDashboardUseCase dashboard) {
        this.dashboard = dashboard;
    }

    @Override
    public Integer call() {
        var snapshot = dashboard.read();
        var out = spec.commandLine().getOut();
        out.println("Financial dashboard");
        out.printf("Accounts: %d%n", snapshot.accountCount());
        if (snapshot.balances().isEmpty()) {
            out.println("No accounts yet.");
            return 0;
        }
        out.printf("%n%-8s %10s %s%n", "Currency", "Accounts", "Total balance");
        for (var balance : snapshot.balances()) {
            var total = balance.total();
            out.printf(
                    "%-8s %10d %s%n",
                    total.currency().getCurrencyCode(),
                    balance.accountCount(),
                    total.amount().toPlainString());
        }
        return 0;
    }
}
