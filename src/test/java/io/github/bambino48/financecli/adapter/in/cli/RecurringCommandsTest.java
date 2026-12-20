package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class RecurringCommandsTest {
    private static final UUID ID = new UUID(0, 41);
    private static final UUID ACCOUNT = new UUID(0, 42);
    private static final UUID CATEGORY = new UUID(0, 43);
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void persistsACreateRequestAndRejectsAmountsOutsideStorageCapacity() {
        var source = QueryJdbcStub.returning(Map.of(
                "id",
                ID,
                "display_name",
                "Salary",
                "category_type",
                "INCOME",
                "currency_code",
                "KWD",
                "currency_fraction_digits",
                3,
                "balance_minor",
                0L,
                "version",
                0L));
        var command = cli(new RecurringCommands.Create(), source);
        assertThat(create(command, "1.125")).isZero();
        assertThat(create(command, "9223372036854775.808")).isEqualTo(2);
        assertThat(UUID.fromString(output.toString().strip())).isNotNull();
        assertThat(errors.toString()).contains("exceeds storage capacity");
    }

    @Test
    void mapsStoredRulesAndAnEmptyBatchBeforeTheFirstOccurrence() {
        var source = QueryJdbcStub.returning(Map.of(
                "id",
                ID,
                "account_id",
                ACCOUNT,
                "category_id",
                CATEGORY,
                "display_name",
                "Salary",
                "transaction_kind",
                "INCOME",
                "amount_minor",
                1125L,
                "currency_code",
                "KWD",
                "currency_fraction_digits",
                3,
                "first_occurrence_on",
                LocalDate.of(2028, 1, 31),
                "frequency",
                "MONTHLY"));
        assertThat(cli(new RecurringCommands.ListPage(), source).execute()).isZero();
        assertThat(cli(new RecurringCommands.Run(), source).execute("--rule", ID.toString(), "--through", "2028-01-30"))
                .isZero();
        assertThat(cli(new RecurringCommands.Run(), source)
                        .execute(
                                "--rule",
                                ID.toString(),
                                "--through",
                                "2028-01-30",
                                "--from-index",
                                Long.toString(Long.MAX_VALUE)))
                .isEqualTo(2);
        assertThat(output.toString().lines())
                .contains(
                        ID + "\t" + ACCOUNT + "\tSalary\tINCOME\tKWD\t1.125\t2028-01-31\tMONTHLY",
                        "Recorded: 0",
                        "Already posted: 0",
                        "Next index: 0");
        assertThat(errors.toString()).contains("exceeds the calendar range");
    }

    @Test
    void rejectsInvalidRangesAndMissingRulesWithStableExitCodes() {
        var list = cli(new RecurringCommands.ListPage(), QueryJdbcStub.failing());
        assertThat(list.execute("--limit", "0")).isEqualTo(2);
        assertThat(list.execute("--limit", "201")).isEqualTo(2);
        assertThat(list.execute("--offset", "-1")).isEqualTo(2);
        assertThat(list.execute()).isEqualTo(3);
        var run = cli(new RecurringCommands.Run(), QueryJdbcStub.returning());
        assertThat(run.execute("--rule", ID.toString(), "--through", "0000-01-01"))
                .isEqualTo(2);
        assertThat(run.execute("--rule", ID.toString(), "--through", "+10000-01-01"))
                .isEqualTo(2);
        assertThat(run.execute("--rule", ID.toString(), "--through", "2028-01-01", "--from-index", "-1"))
                .isEqualTo(2);
        assertThat(run.execute("--rule", ID.toString(), "--through", "2028-01-01", "--limit", "0"))
                .isEqualTo(2);
        assertThat(run.execute("--rule", ID.toString(), "--through", "2028-01-01", "--limit", "201"))
                .isEqualTo(2);
        assertThat(run.execute("--rule", ID.toString(), "--through", "2028-01-01"))
                .isEqualTo(1);
    }

    private CommandLine cli(RecurringCommands.Action action, DataSource source) {
        action.connection = () -> source;
        return CliErrors.configure(new CommandLine(action))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }

    private static int create(CommandLine command, String amount) {
        return command.execute(
                "--account",
                "Cash",
                "--category",
                "Salary",
                "--kind",
                "INCOME",
                "--amount",
                amount,
                "--start",
                "2028-01-31",
                "--frequency",
                "MONTHLY");
    }
}
