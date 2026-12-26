package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.OutputText;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlSavingsRepository;
import io.github.bambino48.financecli.adapter.out.persistence.exception.MonetaryStorageCapacityException;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import io.github.bambino48.financecli.domain.model.SavingsContribution;
import io.github.bambino48.financecli.domain.model.SavingsGoal;
import io.github.bambino48.financecli.domain.model.SavingsGoalId;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

final class SavingsCommands {
    private SavingsCommands() {}

    abstract static class Action implements Callable<Integer> {
        Supplier<DataSource> connection = () -> PostgreSqlComposition.dataSource(System.getenv());

        @Spec
        CommandSpec spec;

        @Option(
                names = {"-h", "--help"},
                usageHelp = true,
                description = "Show this help message and exit.")
        boolean help;

        @Override
        public final Integer call() {
            try {
                return execute();
            } catch (MonetaryStorageCapacityException exception) {
                throw new CliErrors.InputException("The savings amount exceeds storage capacity.");
            }
        }

        abstract int execute();

        final PostgreSqlSavingsRepository repository() {
            return new PostgreSqlSavingsRepository(connection.get());
        }
    }

    @Command(name = "create", description = "Create a savings goal with an exact target.")
    static final class Create extends Action {
        @Option(names = "--name", required = true, description = "Goal name.")
        String name;

        @Option(names = "--target", required = true, description = "Positive decimal target amount.")
        String target;

        @Option(names = "--currency", description = "Goal currency (defaults to FINANCECLI_DEFAULT_CURRENCY or XOF).")
        String currency;

        @Override
        int execute() {
            var goal = new SavingsGoal(
                    new SavingsGoalId(UUID.randomUUID()),
                    name,
                    RecordTransactionCliCommand.parseMoney(
                            target,
                            CurrencySettings.resolve(currency, System.getenv()).getCurrencyCode()));
            repository().addGoal(goal);
            spec.commandLine().getOut().println(goal.id());
            return 0;
        }
    }

    @Command(name = "contribute", description = "Record a contribution in the goal's currency.")
    static final class Contribute extends Action {
        @Option(names = "--goal", required = true, description = "Savings goal ID.")
        UUID goal;

        @Option(names = "--amount", required = true, description = "Positive decimal amount in the goal currency.")
        String amount;

        @Option(names = "--date", description = "Contribution date (YYYY-MM-DD). Defaults to today in UTC.")
        LocalDate date;

        @Override
        int execute() {
            var occurredOn = Optional.ofNullable(date).orElseGet(() -> LocalDate.now(Clock.systemUTC()));
            if (occurredOn.getYear() < 1 || occurredOn.getYear() > 9999) {
                throw new CliErrors.InputException("The contribution year must be between 1 and 9999.");
            }
            var repository = repository();
            var target = requiredGoal(repository, new SavingsGoalId(goal));
            var contribution = new SavingsContribution(
                    UUID.randomUUID(),
                    target.id(),
                    RecordTransactionCliCommand.parseMoney(
                            amount, target.target().currency().getCurrencyCode()),
                    occurredOn);
            repository.addContribution(contribution);
            spec.commandLine().getOut().println(contribution.id());
            return 0;
        }
    }

    abstract static class Page extends Action {
        @Option(names = "--offset", defaultValue = "0", description = "Number of rows to skip.")
        int offset;

        @Option(names = "--limit", defaultValue = "50", description = "Page size from 1 to 200.")
        int limit;

        @Override
        final int execute() {
            if (offset < 0 || limit < 1 || limit > 200) {
                throw new CliErrors.InputException("Use a nonnegative offset and a limit from 1 to 200.");
            }
            print(repository());
            return 0;
        }

        abstract void print(PostgreSqlSavingsRepository repository);
    }

    @Command(name = "status", description = "List savings goals and their current progress.")
    static final class Status extends Page {
        @Override
        void print(PostgreSqlSavingsRepository repository) {
            var result = repository.progress(offset, limit);
            var out = spec.commandLine().getOut();
            out.println("Id\tName\tCurrency\tTarget\tCollected\tRemaining\tPercent\tReached");
            for (var progress : result) {
                var goal = progress.goal();
                out.printf(
                        "%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s%n",
                        goal.id(),
                        OutputText.replaceControls(goal.name(), '?'),
                        goal.target().currency().getCurrencyCode(),
                        goal.target().amount().toPlainString(),
                        progress.collected().amount().toPlainString(),
                        progress.remaining().amount().toPlainString(),
                        progress.percentage().toPlainString(),
                        progress.reached());
            }
        }
    }

    @Command(name = "contributions", description = "List a goal's dated contributions, newest dates first.")
    static final class Contributions extends Page {
        @Option(names = "--goal", required = true, description = "Savings goal ID.")
        UUID goal;

        @Override
        void print(PostgreSqlSavingsRepository repository) {
            var target = requiredGoal(repository, new SavingsGoalId(goal));
            var entries = repository.contributions(target.id(), offset, limit);
            var out = spec.commandLine().getOut();
            out.println("Id\tDate\tCurrency\tAmount");
            for (var entry : entries) {
                out.printf(
                        "%s\t%s\t%s\t%s%n",
                        entry.id(),
                        entry.occurredOn(),
                        entry.amount().currency().getCurrencyCode(),
                        entry.amount().amount().toPlainString());
            }
        }
    }

    private static SavingsGoal requiredGoal(PostgreSqlSavingsRepository repository, SavingsGoalId id) {
        return repository
                .findGoal(id)
                .orElseThrow(() -> new CliErrors.OperationRejectedException("Savings goal not found."));
    }
}
