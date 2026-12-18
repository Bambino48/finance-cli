package io.github.bambino48.financecli.adapter.in.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/** Entry point for the FinanceCLI command line. */
@Command(
        name = "finance-cli",
        mixinStandardHelpOptions = true,
        version = "FinanceCLI 0.1.0-SNAPSHOT",
        description = "Personal finance management from the command line.")
public final class FinanceCli implements Runnable {
    @Spec
    private CommandSpec spec;

    public static void main(String[] args) {
        System.exit(commandLine().execute(args));
    }

    static CommandLine commandLine() {
        CommandLine root = new CommandLine(new FinanceCli());
        FinancialCommands.register(root);
        return root.setParameterExceptionHandler((exception, arguments) -> {
            CommandLine command = exception.getCommandLine();
            command.getErr().println("Invalid arguments. Use --help for usage.");
            return command.getCommandSpec().exitCodeOnInvalidInput();
        });
    }

    @Override
    public void run() {
        spec.commandLine().usage(spec.commandLine().getOut());
    }
}
