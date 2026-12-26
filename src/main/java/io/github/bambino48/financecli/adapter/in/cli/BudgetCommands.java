package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.OutputText;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlBudgetRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlBudgetSpendingRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCategoryRepository;
import io.github.bambino48.financecli.adapter.out.persistence.exception.MonetaryStorageCapacityException;
import io.github.bambino48.financecli.application.exception.CategoryNotFoundException;
import io.github.bambino48.financecli.application.service.TrackBudgetSpendingService;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import io.github.bambino48.financecli.domain.model.Budget;
import io.github.bambino48.financecli.domain.model.BudgetId;
import io.github.bambino48.financecli.domain.model.BudgetPeriod;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

final class BudgetCommands {
    private BudgetCommands() {}

    abstract static class Action implements Callable<Integer> {
        Supplier<DataSource> connection = () -> PostgreSqlComposition.dataSource(System.getenv());

        @Spec
        CommandSpec spec;

        @Option(
                names = {"-h", "--help"},
                usageHelp = true,
                description = "Show this help message and exit.")
        boolean help;
    }

    @Command(name = "create", description = "Create a monthly spending budget for an expense category.")
    static final class Create extends Action {
        @Option(names = "--category", required = true, description = "Expense category name.")
        String category;

        @Option(names = "--amount", required = true, description = "Positive decimal spending limit.")
        String amount;

        @Option(names = "--currency", description = "Budget currency (defaults to FINANCECLI_DEFAULT_CURRENCY or XOF).")
        String currency;

        @Option(names = "--period", defaultValue = "monthly", description = "Budget period (monthly).")
        String period;

        @Option(names = "--month", description = "Calendar month (YYYY-MM). Defaults to the current UTC month.")
        YearMonth month;

        @Override
        public Integer call() {
            if (!"monthly".equalsIgnoreCase(period)) {
                throw new CliErrors.InputException("Use --period monthly.");
            }
            var name = new CategoryName(category);
            var code = CurrencySettings.resolve(currency, System.getenv()).getCurrencyCode();
            var money = RecordTransactionCliCommand.parseMoney(amount, code);
            var selectedMonth = Optional.ofNullable(month).orElseGet(() -> YearMonth.now(Clock.systemUTC()));
            if (selectedMonth.getYear() < 1 || selectedMonth.getYear() > 9999) {
                throw new CliErrors.InputException("The budget year must be between 1 and 9999.");
            }
            var dates = BudgetPeriod.monthly(selectedMonth);
            var source = connection.get();
            var categories = new PostgreSqlCategoryRepository(source);
            var id = categories
                    .findIdByNameAndType(name, CategoryType.EXPENSE)
                    .orElseThrow(CategoryNotFoundException::new);
            var expenseCategory = categories.findById(id).orElseThrow(CategoryNotFoundException::new);
            var budget = new Budget(new BudgetId(UUID.randomUUID()), expenseCategory, money, dates);
            try {
                if (!new PostgreSqlBudgetRepository(source).add(budget)) {
                    throw new CliErrors.OperationRejectedException(
                            "A budget already exists for that category, currency and period.");
                }
            } catch (MonetaryStorageCapacityException exception) {
                throw new CliErrors.InputException("The budget amount exceeds storage capacity.");
            }
            spec.commandLine().getOut().println(budget.id());
            return 0;
        }
    }

    abstract static class Page extends Action {
        @Option(names = "--offset", defaultValue = "0", description = "Number of budgets to skip.")
        int offset;

        @Option(names = "--limit", defaultValue = "50", description = "Page size from 1 to 200.")
        int limit;

        @Override
        public final Integer call() {
            if (offset < 0 || limit < 1 || limit > 200) {
                throw new CliErrors.InputException("Use a nonnegative offset and a limit from 1 to 200.");
            }
            var source = connection.get();
            var budgets = new PostgreSqlBudgetRepository(source).list(offset, limit);
            print(source, budgets);
            return 0;
        }

        abstract void print(DataSource source, List<Budget> budgets);
    }

    @Command(name = "list", description = "List persisted budget definitions, newest periods first.")
    static final class ListPage extends Page {
        @Override
        void print(DataSource source, List<Budget> budgets) {
            var out = spec.commandLine().getOut();
            out.println("Id\tCategory\tFrom\tTo\tCurrency\tLimit");
            budgets.forEach(budget -> out.println(summary(budget)));
        }
    }

    @Command(name = "status", description = "Show posted spending and exact overspending for each listed budget.")
    static final class Status extends Page {
        @Override
        void print(DataSource source, List<Budget> budgets) {
            var tracker = new TrackBudgetSpendingService(new PostgreSqlBudgetSpendingRepository(source));
            var statuses = budgets.stream().map(tracker::status).toList();
            var out = spec.commandLine().getOut();
            out.println("Id\tCategory\tFrom\tTo\tCurrency\tLimit\tSpent\tOverspent");
            for (var status : statuses) {
                var excess = status.overspendingAlert()
                        .map(value -> value.amount().toPlainString())
                        .orElse("-");
                out.printf(
                        "%s\t%s\t%s%n",
                        summary(status.budget()), status.spent().amount().toPlainString(), excess);
            }
        }
    }

    private static String summary(Budget budget) {
        return String.join(
                "\t",
                budget.id().toString(),
                OutputText.replaceControls(budget.category().name().value(), '?'),
                budget.period().startInclusive().toString(),
                budget.period().endInclusive().toString(),
                budget.spendingLimit().currency().getCurrencyCode(),
                budget.spendingLimit().amount().toPlainString());
    }
}
