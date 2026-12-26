package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.OutputText;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCategoryRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlFinancialUnitOfWork;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlPostedTransactionLookup;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlRecurringRuleRepository;
import io.github.bambino48.financecli.adapter.out.persistence.exception.MonetaryStorageCapacityException;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.CategoryNotFoundException;
import io.github.bambino48.financecli.application.service.PostDueRecurringTransactionsService;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.RecurrenceFrequency;
import io.github.bambino48.financecli.domain.model.RecurringTransaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

final class RecurringCommands {
    private RecurringCommands() {}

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

    @Command(name = "create", description = "Persist an income or expense rule without posting transactions.")
    static final class Create extends Action {
        @Option(names = "--account", required = true, description = "Account name.")
        String account;

        @Option(names = "--category", required = true, description = "Category matching the transaction kind.")
        String category;

        @Option(names = "--kind", required = true, description = "Transaction kind: ${COMPLETION-CANDIDATES}.")
        TransactionKind kind;

        @Option(names = "--amount", required = true, description = "Positive decimal amount in the account currency.")
        String amount;

        @Option(names = "--start", required = true, description = "First occurrence date (YYYY-MM-DD).")
        LocalDate start;

        @Option(names = "--frequency", required = true, description = "Recurrence frequency: ${COMPLETION-CANDIDATES}.")
        RecurrenceFrequency frequency;

        @Option(names = "--description", defaultValue = "", description = "Optional transaction description.")
        String description;

        @Override
        public Integer call() {
            validateDate(start);
            var accountName = new AccountName(account);
            var categoryName = new CategoryName(category);
            var note = new TransactionDescription(description);
            var source = connection.get();
            var target = new PostgreSqlAccountRepository(source)
                    .findByName(accountName)
                    .orElseThrow(AccountNotFoundException::new);
            var money = RecordTransactionCliCommand.parseMoney(
                    amount, target.currency().getCurrencyCode());
            var categories = new PostgreSqlCategoryRepository(source);
            var categoryId = categories
                    .findIdByNameAndType(categoryName, kind.requiredCategoryType())
                    .orElseThrow(CategoryNotFoundException::new);
            var expenseOrIncome = categories.findById(categoryId).orElseThrow(CategoryNotFoundException::new);
            var rule = new RecurringTransaction(
                    UUID.randomUUID(), target.id(), expenseOrIncome, kind, money, start, frequency, note);
            try {
                new PostgreSqlRecurringRuleRepository(source).add(rule);
            } catch (MonetaryStorageCapacityException exception) {
                throw new CliErrors.InputException("The recurring amount exceeds storage capacity.");
            }
            spec.commandLine().getOut().println(rule.id());
            return 0;
        }
    }

    @Command(name = "list", description = "List stored recurring transaction rules.")
    static final class ListPage extends Action {
        @Option(names = "--offset", defaultValue = "0", description = "Number of rules to skip.")
        int offset;

        @Option(names = "--limit", defaultValue = "50", description = "Page size from 1 to 200.")
        int limit;

        @Override
        public Integer call() {
            if (offset < 0 || limit < 1 || limit > 200) {
                throw new CliErrors.InputException("Use a nonnegative offset and a limit from 1 to 200.");
            }
            var rules = new PostgreSqlRecurringRuleRepository(connection.get()).list(offset, limit);
            var out = spec.commandLine().getOut();
            out.println("Id\tAccount id\tCategory\tKind\tCurrency\tAmount\tStart\tFrequency");
            for (var rule : rules) {
                out.printf(
                        "%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s%n",
                        rule.id(),
                        rule.accountId().value(),
                        OutputText.replaceControls(rule.category().name().value(), '?'),
                        rule.kind(),
                        rule.amount().currency().getCurrencyCode(),
                        rule.amount().amount().toPlainString(),
                        rule.firstOccurrenceOn(),
                        rule.frequency());
            }
            return 0;
        }
    }

    @Command(name = "run", description = "Post a bounded batch for a stored rule through a financial date.")
    static final class Run extends Action {
        @Option(names = "--rule", required = true, description = "Recurring rule ID.")
        UUID ruleId;

        @Option(names = "--through", required = true, description = "Inclusive posting cutoff (YYYY-MM-DD).")
        LocalDate through;

        @Option(names = "--from-index", defaultValue = "0", description = "First occurrence index, starting at zero.")
        long fromIndex;

        @Option(names = "--limit", defaultValue = "50", description = "Batch size from 1 to 200.")
        int limit;

        @Override
        public Integer call() {
            validateDate(through);
            if (fromIndex < 0 || limit < 1 || limit > 200) {
                throw new CliErrors.InputException("Use a nonnegative occurrence index and a limit from 1 to 200.");
            }
            var source = connection.get();
            var rule = new PostgreSqlRecurringRuleRepository(source)
                    .find(ruleId)
                    .orElseThrow(() -> new CliErrors.OperationRejectedException("Recurring rule not found."));
            try {
                rule.occurrenceOn(fromIndex);
            } catch (DateTimeException | ArithmeticException exception) {
                throw new CliErrors.InputException("The occurrence index exceeds the calendar range.");
            }
            var service = new PostDueRecurringTransactionsService(
                    new PostgreSqlAccountRepository(source),
                    new PostgreSqlCategoryRepository(source),
                    new PostgreSqlFinancialUnitOfWork(source),
                    new PostgreSqlPostedTransactionLookup(source),
                    Clock.systemUTC());
            var result = service.postDue(rule, fromIndex, through, limit);
            spec.commandLine()
                    .getOut()
                    .printf(
                            "Recorded: %d%nAlready posted: %d%nNext index: %d%n",
                            result.recorded(), result.alreadyPosted(), result.nextIndex());
            return 0;
        }
    }

    private static void validateDate(LocalDate date) {
        if (date.getYear() < 1 || date.getYear() > 9999) {
            throw new CliErrors.InputException("The financial year must be between 1 and 9999.");
        }
    }
}
