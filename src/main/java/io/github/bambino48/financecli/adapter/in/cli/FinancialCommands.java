package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.domain.model.TransactionKind;
import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;

/** Command names and help for the first financial workflows. */
final class FinancialCommands {
    private FinancialCommands() {}

    static void register(CommandLine root) {
        root.addSubcommand("init", new InitCliCommand());
        root.addSubcommand("backup", new BackupCliCommand());
        root.addSubcommand("backup-verify", new BackupVerifyCliCommand());
        root.addSubcommand("restore", new RestoreCliCommand());
        root.addSubcommand(
                "currency",
                group("Inspect currencies, preview conversions and browse recorded rates.")
                        .addSubcommand("list", new CurrencyCommands.ListCurrencies())
                        .addSubcommand("convert", new CurrencyCommands.Convert())
                        .addSubcommand("history", new ExchangeRateHistoryCliCommand()));
        root.addSubcommand(
                "journal",
                group("Browse and verify the accounting journal.")
                        .addSubcommand("list", new JournalListCliCommand())
                        .addSubcommand("verify", new JournalVerifyCliCommand())
                        .addSubcommand("reverse", new JournalReverseCliCommand())
                        .addSubcommand("reconcile", new JournalReconcileCliCommand()));
        root.addSubcommand("dashboard", new DashboardCliCommand());
        root.addSubcommand("cash-flow", new CashFlowCliCommand());
        root.addSubcommand("export", new ExportCliCommand());
        root.addSubcommand("import", new ImportCsvCliCommand());
        root.addSubcommand(
                "recurring",
                group("Manage recurring income and expense rules.")
                        .addSubcommand("create", new RecurringCommands.Create())
                        .addSubcommand("list", new RecurringCommands.ListPage())
                        .addSubcommand("run", new RecurringCommands.Run()));
        root.addSubcommand(
                "savings",
                group("Manage savings goals and contributions.")
                        .addSubcommand("create", new SavingsCommands.Create())
                        .addSubcommand("contribute", new SavingsCommands.Contribute())
                        .addSubcommand("contributions", new SavingsCommands.Contributions())
                        .addSubcommand("status", new SavingsCommands.Status()));
        root.addSubcommand(
                "budget",
                group("Manage monthly spending budgets.")
                        .addSubcommand("create", new BudgetCommands.Create())
                        .addSubcommand("list", new BudgetCommands.ListPage())
                        .addSubcommand("status", new BudgetCommands.Status()));
        root.addSubcommand(
                "report",
                group("View financial reports.")
                        .addSubcommand("monthly", new MonthlyReportCliCommand())
                        .addSubcommand("annual", new AnnualReportCliCommand())
                        .addSubcommand("expenses-by-category", new CategorySpendingCliCommand())
                        .addSubcommand("compare", new ComparePeriodsCliCommand())
                        .addSubcommand("forecast", new ForecastCliCommand()));
        root.addSubcommand(
                "account",
                group("Manage accounts and balances.")
                        .addSubcommand("create", new AccountCommands.Create())
                        .addSubcommand("list", new AccountCommands.ListPage())
                        .addSubcommand("balance", new AccountCommands.Balance()));
        root.addSubcommand(
                "category",
                group("Manage transaction categories.").addSubcommand("create", new CreateCategoryCliCommand()));
        root.addSubcommand(
                "income",
                group("Manage income.").addSubcommand("add", new RecordTransactionCliCommand(TransactionKind.INCOME)));
        root.addSubcommand(
                "expense",
                group("Manage expenses.")
                        .addSubcommand("add", new RecordTransactionCliCommand(TransactionKind.EXPENSE)));
        root.addSubcommand("transfer", new TransferCliCommand());
        root.addSubcommand(
                "transaction",
                group("Browse financial history.")
                        .addSubcommand("list", new TransactionHistoryCliCommand())
                        .addSubcommand("search", new TransactionHistoryCliCommand())
                        .addSubcommand("match", new TransactionMatchCliCommand()));
    }

    private static CommandLine group(String description) {
        CommandAction action = new CommandAction();
        CommandSpec spec = described(CommandSpec.wrapWithoutInspection(action), description);
        action.command = new CommandLine(spec);
        return action.command;
    }

    private static CommandSpec described(CommandSpec spec, String description) {
        spec.usageMessage().description(description);
        spec.addOption(OptionSpec.builder("-h", "--help")
                .type(boolean.class)
                .usageHelp(true)
                .description("Show this help message and exit.")
                .build());
        return spec;
    }

    private static final class CommandAction implements java.util.concurrent.Callable<Integer> {
        private CommandLine command;

        @Override
        public Integer call() {
            command.usage(command.getOut());
            return command.getCommandSpec().exitCodeOnSuccess();
        }
    }
}
