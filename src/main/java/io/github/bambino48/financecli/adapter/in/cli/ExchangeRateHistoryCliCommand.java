package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlExchangeRateHistory;
import io.github.bambino48.financecli.application.exception.InvalidDateRangeException;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import java.time.LocalDate;
import java.util.Objects;
import java.util.function.Supplier;
import javax.sql.DataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "history", description = "List the rates and rounding used by posted transfers for a currency pair.")
final class ExchangeRateHistoryCliCommand extends CurrencyCommands.Action {
    private final Supplier<DataSource> connection;

    @Option(names = "--from", required = true, description = "Source currency code.")
    private String from;

    @Option(names = "--to", required = true, description = "Destination currency code.")
    private String to;

    @Option(names = "--since", description = "Earliest financial date, inclusive (YYYY-MM-DD).")
    private LocalDate since;

    @Option(names = "--until", description = "Latest financial date, inclusive (YYYY-MM-DD).")
    private LocalDate until;

    @Option(names = "--limit", defaultValue = "50", description = "Number of rates from 1 to 200.")
    private int limit;

    @Option(names = "--offset", defaultValue = "0", description = "Number of rates to skip.")
    private int offset;

    ExchangeRateHistoryCliCommand() {
        this(() -> PostgreSqlComposition.dataSource(System.getenv()));
    }

    ExchangeRateHistoryCliCommand(Supplier<DataSource> connection) {
        this.connection = connection;
    }

    @Override
    public Integer call() {
        var source = CurrencySettings.parse(from);
        var destination = CurrencySettings.parse(to);
        if (source.equals(destination)) {
            throw new CliErrors.InputException("Choose distinct source and destination currencies.");
        }
        if (since != null && until != null && since.isAfter(until)) {
            throw new InvalidDateRangeException();
        }
        if (offset < 0 || limit < 1 || limit > 200) {
            throw new CliErrors.InputException("Use a nonnegative offset and a limit from 1 to 200.");
        }
        var rates = new PostgreSqlExchangeRateHistory(connection.get())
                .list(source, destination, since, until, limit, offset);
        var out = spec.commandLine().getOut();
        out.println("Transfer ID\tDate\tRecorded at\tFrom\tTo\tRate\tRounding\tReversal ID");
        for (var rate : rates) {
            out.printf(
                    "%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s%n",
                    rate.transferId(),
                    rate.occurredOn(),
                    rate.recordedAt(),
                    source.getCurrencyCode(),
                    destination.getCurrencyCode(),
                    rate.rate().unitsPerSource().toPlainString(),
                    rate.rounding(),
                    Objects.toString(rate.reversalId(), "-"));
        }
        return 0;
    }
}
