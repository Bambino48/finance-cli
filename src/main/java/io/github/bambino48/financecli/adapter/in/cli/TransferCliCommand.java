package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountRepository;
import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlFinancialUnitOfWork;
import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import io.github.bambino48.financecli.application.port.in.TransferFundsCommand;
import io.github.bambino48.financecli.application.service.TransferFundsService;
import io.github.bambino48.financecli.domain.model.AccountName;
import io.github.bambino48.financecli.domain.model.ExchangeRate;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.Transfer;
import io.github.bambino48.financecli.domain.model.TransferId;
import java.math.RoundingMode;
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

@Command(
        name = "transfer",
        description = "Transfer funds between accounts, with an explicit quote when currencies differ.")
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

    @Option(names = "--currency", required = true, description = "ISO currency code of the source account.")
    private String currency;

    @Option(names = "--rate", description = "Destination units per source unit for a cross-currency transfer.")
    private String rate;

    @Option(names = "--rounding", description = "Destination rounding mode, such as HALF_EVEN.")
    private RoundingMode rounding;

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
        var sourceName = new AccountName(from);
        var destinationName = new AccountName(to);
        Money money = RecordTransactionCliCommand.parseMoney(amount, currency);
        if ((rate == null) != (rounding == null)) {
            throw new CliErrors.InputException("Provide --rate and --rounding together.");
        }
        var quote = rate == null ? null : CurrencyCommands.parseDecimal(rate);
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
        var conversion = quote == null
                ? null
                : new Transfer.Conversion(new ExchangeRate(money.currency(), destination.currency(), quote), rounding);
        var command = new TransferFundsCommand(source.id(), destination.id(), money, occurredOn, note, conversion);
        try {
            var result = service.transfer(command);
            spec.commandLine().getOut().println(result.transfer().id().value());
        } catch (ArithmeticException exception) {
            throw new CliErrors.InputException("Conversion requires rounding in the destination currency.");
        }
        return 0;
    }
}
