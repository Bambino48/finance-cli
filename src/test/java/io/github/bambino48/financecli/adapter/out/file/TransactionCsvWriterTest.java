package io.github.bambino48.financecli.adapter.out.file;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.application.port.in.TransactionEntryKind;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import java.io.IOException;
import java.io.StringWriter;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.commons.csv.CSVFormat;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TransactionCsvWriterTest {
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '~', textBlock = """
            =1+1| '=1+1
            +2| '+2
            -3| '-3
            @total| '@total
            ＋4| '＋4
            ~\u200B=1~| ~' =1~
            ~\uFE0F＋note~| ~'\uFE0F＋note~
            ~\uFE0F\u2028@note~| ~'\uFE0F @note~
            ~–ordinary~| ~–ordinary~
            Café, "tea"| Café, "tea"
            """)
    void quotesFieldsAndNeutralizesFormulas(String description, String expected) throws IOException {
        var writer = new StringWriter();
        var entry = new TransactionView(
                UUID.randomUUID(),
                new AccountId(UUID.randomUUID()),
                Money.of("1.125", "KWD"),
                TransactionEntryKind.TRANSFER_OUT,
                Optional.empty(),
                LocalDate.of(2026, 1, 1),
                Instant.EPOCH,
                new TransactionDescription(description));
        new TransactionCsvWriter().write(writer, List.of(entry));
        assertThat(writer.toString()).contains("\r\n");
        try (var parser = CSVFormat.RFC4180
                .builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .get()
                .parse(new java.io.StringReader(writer.toString()))) {
            assertThat(parser.getRecords()).singleElement().satisfies(row -> {
                assertThat(row.get("description")).isEqualTo(expected);
                assertThat(row.get("amount")).isEqualTo("1.125");
                assertThat(row.get("currency")).isEqualTo("KWD");
                assertThat(row.get("category_id")).isEmpty();
            });
        }
    }
}
