package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.domain.model.TransactionKind;
import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;

/** Command names and help for the first financial workflows. */
final class FinancialCommands {
    private FinancialCommands() {}

    static void register(CommandLine root) {
        root.addSubcommand("init", pending("Initialize financial storage."));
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
        root.addSubcommand("transfer", pending("Transfer funds between accounts."));
        root.addSubcommand(
                "transaction",
                group("Browse financial history.")
                        .addSubcommand("list", pending("List transactions."))
                        .addSubcommand("search", pending("Search transactions.")));
    }

    private static CommandLine group(String description) {
        return command(description, true);
    }

    private static CommandLine pending(String description) {
        return command(description, false);
    }

    private static CommandLine command(String description, boolean group) {
        CommandAction action = new CommandAction(group);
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
        private final boolean group;
        private CommandLine command;

        private CommandAction(boolean group) {
            this.group = group;
        }

        @Override
        public Integer call() {
            if (group) {
                command.usage(command.getOut());
                return command.getCommandSpec().exitCodeOnSuccess();
            }
            command.getErr().println("This command is not available yet.");
            return command.getCommandSpec().exitCodeOnExecutionException();
        }
    }
}
