package io.github.bambino48.financecli.adapter.in.cli;

import java.time.Clock;
import java.util.function.Consumer;
import picocli.CommandLine;

/** Emits one redacted completion event for each audited CLI invocation. */
final class CliAudit {
    private CliAudit() {}

    static void install(CommandLine root, Clock clock, Consumer<String> sink) {
        var execution = root.getExecutionStrategy();
        root.setExecutionStrategy(result -> {
            int code = execution.execute(result);
            var command = result.asCommandLineList().getLast();
            if (command != root
                    && command.getSubcommands().isEmpty()
                    && !(command.getCommand() instanceof CliHelp)
                    && result.asCommandLineList().stream().noneMatch(CliAudit::requestedHelp)) {
                emit(clock, sink, action(command), code);
            }
            return code;
        });

        var executionErrors = root.getExecutionExceptionHandler();
        root.setExecutionExceptionHandler((error, command, result) -> {
            int code = executionErrors.handleExecutionException(error, command, result);
            emit(clock, sink, action(command), code);
            return code;
        });

        var parameterErrors = root.getParameterExceptionHandler();
        root.setParameterExceptionHandler((error, arguments) -> {
            int code = parameterErrors.handleParseException(error, arguments);
            emit(clock, sink, "cli.parse", code);
            return code;
        });
    }

    private static boolean requestedHelp(CommandLine command) {
        return command.isUsageHelpRequested() || command.isVersionHelpRequested();
    }

    private static String action(CommandLine command) {
        return command.getCommandSpec().qualifiedName().replace(' ', '.');
    }

    private static void emit(Clock clock, Consumer<String> sink, String action, int code) {
        String outcome = switch (code) {
            case 0 -> "success";
            case 1 -> "rejected";
            case 2 -> "invalid_input";
            default -> "failure";
        };
        sink.accept("audit timestamp=%s action=%s outcome=%s exit_code=%d"
                .formatted(clock.instant(), action, outcome, code));
    }
}
