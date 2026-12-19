package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlFinancialUnitOfWork;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.exception.FinancialCommitConflictException;
import io.github.bambino48.financecli.application.port.in.TransferFundsCommand;
import io.github.bambino48.financecli.application.service.TransferFundsService;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransferId;
import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InsufficientFundsException;
import io.github.bambino48.financecli.domain.model.exception.SameAccountTransferException;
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

@Command(name = "transfer", description = "Transfer funds between two accounts in the same currency.")
final class TransferCliCommand implements Callable<Integer> {
    private final Supplier<DataSource> connection;
    private final Clock clock;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--from", required = true, description = "Source account name.")
    private String from;

    @Option(names = "--to", required = true, description = "Destination account name.")
    private String to;

    @Option(names = "--amount", required = true, description = "Positive decimal amount.")
    private String amount;

    @Option(names = "--currency", required = true, description = "ISO currency code matching both accounts.")
    private String currency;

    @Option(names = "--date", description = "Occurred date (YYYY-MM-DD). Defaults to today in UTC.")
    private LocalDate date;

    @Option(names = "--description", defaultValue = "", description = "Optional transfer description.")
    private String description;

    TransferCliCommand() {
        this(() -> AccountCommands.dataSource(System.getenv()), Clock.systemUTC());
    }

    TransferCliCommand(Supplier<DataSource> connection, Clock clock) {
        this.connection = connection;
        this.clock = clock;
    }

    @Override
    public Integer call() {
        try {
            var sourceName = new AccountName(from);
            var destinationName = new AccountName(to);
            Money money = RecordTransactionCliCommand.parseMoney(amount, currency);
            var note = new TransactionDescription(description);
            LocalDate occurredOn = Optional.ofNullable(date).orElseGet(() -> LocalDate.now(clock));
            DataSource dataSource = connection.get();
            var accounts = new PostgreSqlAccountRepository(dataSource);
            var source = accounts.findByName(sourceName).orElseThrow(AccountNotFoundException::new);
            var destination = accounts.findByName(destinationName).orElseThrow(AccountNotFoundException::new);
            var service = new TransferFundsService(
                    accounts,
                    new PostgreSqlFinancialUnitOfWork(dataSource),
                    () -> new TransferId(UUID.randomUUID()),
                    clock);
            var result =
                    service.transfer(new TransferFundsCommand(source.id(), destination.id(), money, occurredOn, note));
            spec.commandLine().getOut().println(result.transfer().id().value());
            return 0;
        } catch (AccountNotFoundException exception) {
            return error("Source or destination account not found.", 1);
        } catch (InsufficientFundsException exception) {
            return error("Insufficient funds.", 1);
        } catch (SameAccountTransferException exception) {
            return error("Source and destination must be different accounts.", 2);
        } catch (CurrencyMismatchException exception) {
            return error("Currency must match both accounts.", 2);
        } catch (FinancialCommitConflictException exception) {
            return error("An account changed concurrently. Retry the transfer.", 1);
        } catch (IllegalArgumentException exception) {
            return error("Invalid transfer arguments. Use --help for usage.", 2);
        } catch (RuntimeException exception) {
            return error("Could not record the transfer. Check local PostgreSQL configuration and schema.", 1);
        }
    }

    private int error(String message, int code) {
        spec.commandLine().getErr().println(message);
        return code;
    }
}
