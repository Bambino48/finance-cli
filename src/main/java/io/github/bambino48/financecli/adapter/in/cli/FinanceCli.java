package io.github.bambino48.financecli.adapter.in.cli;

import java.time.Clock;
import org.slf4j.LoggerFactory;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Help;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ScopeType;
import picocli.CommandLine.Spec;

/** Entry point for the FinanceCLI command line. */
@Command(
        name = "finance-cli",
        mixinStandardHelpOptions = true,
        version = "FinanceCLI 0.4.0",
        description = "Personal finance management from the command line.")
public final class FinanceCli implements Runnable {
    @Option(names = "--no-color", scope = ScopeType.INHERIT, description = "Disable ANSI colors in help.")
    private boolean noColor;

    @Spec
    private CommandSpec spec;

    public static void main(String[] args) {
        var root = commandLine();
        if ("true".equalsIgnoreCase(System.getenv("FINANCECLI_AUDIT"))) {
            var logger = LoggerFactory.getLogger("financecli.audit");
            CliAudit.install(root, Clock.systemUTC(), logger::info);
        }
        System.exit(root.execute(args));
    }

    static CommandLine commandLine() {
        FinanceCli application = new FinanceCli();
        CommandLine root = new CommandLine(application);
        FinancialCommands.register(root);
        CliHelp.install(root);
        CommandLine.RunLast execution = new CommandLine.RunLast();
        root.setExecutionStrategy(result -> {
            if (!application.noColor) {
                return execution.execute(result);
            }
            Help.ColorScheme previous = root.getColorScheme();
            root.setColorScheme(Help.defaultColorScheme(Help.Ansi.OFF));
            try {
                return execution.execute(result);
            } finally {
                root.setColorScheme(previous);
            }
        });
        return CliErrors.configure(root);
    }

    @Override
    public void run() {
        spec.commandLine().usage(spec.commandLine().getOut());
    }
}
