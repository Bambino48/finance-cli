package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.port.in.ReadAccountReconciliation;
import io.github.bambino48.financecli.domain.model.AccountName;
import java.util.Optional;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "reconcile", description = "Compare stored account balances with the complete accounting journal.")
final class JournalReconcileCliCommand implements Callable<Integer> {
    private final ReadAccountReconciliation reconciliation;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--account", description = "Check only this account by name.")
    private String account;

    JournalReconcileCliCommand(ReadAccountReconciliation reconciliation) {
        this.reconciliation = reconciliation;
    }

    @Override
    public Integer call() {
        var key = Optional.ofNullable(account)
                .map(AccountName::new)
                .map(AccountName::normalizedKey)
                .orElse(null);
        var balances = reconciliation.reconcile(key);
        if (key != null && balances.isEmpty()) {
            throw new AccountNotFoundException();
        }
        var out = spec.commandLine().getOut();
        out.println("Account id\tCurrency\tStored\tJournal\tDifference");
        int discrepancies = 0;
        for (var balance : balances) {
            var difference = balance.difference();
            if (!difference.isZero()) {
                discrepancies++;
            }
            out.printf(
                    "%s\t%s\t%s\t%s\t%s%n",
                    balance.account().value(),
                    difference.currency().getCurrencyCode(),
                    balance.stored().amount().toPlainString(),
                    balance.journal().amount().toPlainString(),
                    difference.amount().toPlainString());
        }
        out.printf("Accounts checked: %d. Discrepancies: %d.%n", balances.size(), discrepancies);
        return discrepancies == 0 ? 0 : 1;
    }
}
