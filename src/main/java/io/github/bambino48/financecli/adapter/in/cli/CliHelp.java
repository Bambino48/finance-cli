package io.github.bambino48.financecli.adapter.in.cli;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

/** Navigable help and examples for the public CLI. */
@Command(name = "help", description = "Show help for a command or subcommand.")
final class CliHelp implements Callable<Integer> {
    @Spec
    private CommandSpec spec;

    @Parameters(arity = "0..*", paramLabel = "COMMAND", description = "Command path, for example transaction search.")
    private List<String> path = List.of();

    static void install(CommandLine root) {
        root.addSubcommand("help", new CliHelp());
        root.getCommandSpec()
                .usageMessage()
                .footer(
                        "Use finance-cli help COMMAND to see options and examples.",
                        "Account and transaction operations use a configured local PostgreSQL database.",
                        "Exit codes: 0 success, 1 operation refused, 2 invalid arguments, 3 technical failure.");
        example(root, "init", "");
        example(root, "currency list", "");
        example(root, "currency convert", "--amount 100 --from USD --to XOF --rate 600.25 --rounding HALF_EVEN");
        example(root, "import", "--account Cash --file imports/transactions.csv");
        example(root, "transaction match", "--account Cash --file imports/transactions.csv");
        example(root, "journal list", "--limit 20");
        example(root, "journal verify", "--limit 20");
        example(root, "journal reconcile", "--account Cash");
        example(root, "journal reverse", "--origin EXTERNAL --id <operation-id> --reason Duplicate");
        example(root, "dashboard", "");
        example(root, "cash-flow", "--from 2026-01-01 --to 2026-01-31");
        example(root, "budget create", "--category Transport --amount 50000 --period monthly --month 2026-01");
        example(root, "budget list", "");
        example(root, "budget status", "");
        example(
                root,
                "recurring create",
                "--account Cash --category Salary --kind INCOME --amount 1000 --start 2026-01-31 --frequency MONTHLY");
        example(root, "recurring list", "");
        example(root, "recurring run", "--rule <rule-id> --through 2026-03-31");
        example(root, "savings create", "--name Laptop --target 350000 --currency XOF");
        example(root, "savings contribute", "--goal <goal-id> --amount 25000");
        example(root, "savings contributions", "--goal <goal-id>");
        example(root, "savings status", "");
        example(
                root,
                "export",
                "--format csv --account Cash --output exports/cash.csv",
                "--format json --account Cash --output exports/cash.json");
        example(root, "report monthly", "--month 2026-01");
        example(root, "report annual", "--year 2026");
        example(
                root,
                "report forecast",
                "--baseline-from 2026-01-01 --baseline-to 2026-01-31 --from 2026-02-01 --to 2026-02-28");
        example(root, "report expenses-by-category", "--from 2026-01-01 --to 2026-01-31");
        example(
                root,
                "report compare",
                "--baseline-from 2026-01-01 --baseline-to 2026-01-31 --from 2026-02-01 --to 2026-02-28");
        example(root, "account create", "--name Cash --currency XOF");
        example(root, "account list", "--limit 20 --offset 0");
        example(root, "account balance", "--name Cash");
        example(root, "category create", "--name Transport --type EXPENSE");
        example(root, "income add", "--account Cash --category Salary --amount 1000 --currency XOF");
        example(root, "expense add", "--account Cash --category Transport --amount 50 --currency XOF");
        example(root, "transfer", "--from Cash --to Wallet --amount 250 --currency XOF");
        example(root, "transaction list", "--account Cash --limit 20");
        example(root, "transaction search", "--account Cash --kind EXPENSE --min-amount 50 --sort AMOUNT_DESC");
        example(root, "help", "transaction search");
    }

    private static void example(CommandLine root, String path, String... arguments) {
        var examples = Stream.of(arguments).map(args -> ("  finance-cli " + path + " " + args).stripTrailing());
        find(root, List.of(path.split(" ")))
                .getCommandSpec()
                .usageMessage()
                .footer(Stream.concat(Stream.of(arguments.length == 1 ? "Example:" : "Examples:"), examples)
                        .toArray(String[]::new));
    }

    @Override
    public Integer call() {
        CommandLine root = spec.parent().commandLine();
        find(root, path).usage(root.getOut());
        return 0;
    }

    private static CommandLine find(CommandLine root, List<String> path) {
        CommandLine target = root;
        for (String part : path) {
            target = Optional.ofNullable(target.getSubcommands().get(part))
                    .orElseThrow(() -> new CliErrors.InputException("Unknown help topic. Use --help to see commands."));
        }
        return target;
    }
}
