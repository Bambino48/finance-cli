package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.OutputText;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountQueryRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.port.in.CreateAccountCommand;
import io.github.bambino48.financecli.application.port.in.ListAccountsQuery;
import io.github.bambino48.financecli.application.service.CreateAccountService;
import io.github.bambino48.financecli.application.service.GetAccountBalanceService;
import io.github.bambino48.financecli.application.service.ListAccountsService;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import io.github.bambino48.financecli.domain.model.Account;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Money;
import java.util.UUID;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

final class AccountCommands {
    private AccountCommands() {}

    abstract static class Action implements Callable<Integer> {
        java.util.function.Supplier<javax.sql.DataSource> connection =
                () -> PostgreSqlComposition.dataSource(System.getenv());

        @Spec
        CommandSpec spec;

        @Option(
                names = {"-h", "--help"},
                usageHelp = true,
                description = "Show this help message and exit.")
        boolean help;

        @Override
        public final Integer call() {
            return execute();
        }

        abstract int execute();

        final void printAccount(Account account) {
            spec.commandLine()
                    .getOut()
                    .printf(
                            "%s\t%s\t%s%n",
                            account.id().value(),
                            OutputText.replaceControls(account.name().value(), '?'),
                            format(account.balance()));
        }
    }

    @Command(name = "create", description = "Create an account with a zero opening balance.")
    static final class Create extends Action {
        @Option(names = "--name", required = true, description = "Account name.")
        String name;

        @Option(
                names = "--currency",
                description = "ISO currency code (defaults to FINANCECLI_DEFAULT_CURRENCY or XOF).")
        String currency;

        @Override
        int execute() {
            var command = new CreateAccountCommand(
                    new AccountName(name), CurrencySettings.resolve(currency, System.getenv()));
            var service = new CreateAccountService(
                    new PostgreSqlAccountRepository(connection.get()), () -> new AccountId(UUID.randomUUID()));
            printAccount(service.create(command));
            return 0;
        }
    }

    @Command(name = "list", description = "List a page of accounts and their balances.")
    static final class ListPage extends Action {
        @Option(names = "--offset", defaultValue = "0", description = "Number of accounts to skip.")
        int offset;

        @Option(names = "--limit", defaultValue = "50", description = "Page size from 1 to 200.")
        int limit;

        @Override
        int execute() {
            var query = new ListAccountsQuery(offset, limit);
            var service = new ListAccountsService(new PostgreSqlAccountQueryRepository(connection.get()));
            service.listAccounts(query).forEach(this::printAccount);
            return 0;
        }
    }

    @Command(name = "balance", description = "Show the balance of one account.")
    static final class Balance extends Action {
        @Option(names = "--name", required = true, description = "Account name.")
        String name;

        @Override
        int execute() {
            AccountName accountName = new AccountName(name);
            var repository = new PostgreSqlAccountRepository(connection.get());
            return new GetAccountBalanceService(repository::findByName)
                    .balance(accountName)
                    .map(balance -> {
                        spec.commandLine().getOut().println(format(balance));
                        return 0;
                    })
                    .orElseThrow(AccountNotFoundException::new);
        }
    }

    private static String format(Money money) {
        return money.amount().toPlainString() + " " + money.currency().getCurrencyCode();
    }
}
