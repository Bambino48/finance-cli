package io.github.bambino48.financecli.adapter.out.file;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonToken;
import io.github.bambino48.financecli.application.port.in.TransactionEntryKind;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import java.io.IOException;
import java.io.StringWriter;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransactionJsonWriterTest {
    @Test
    void preservesExactAmountsUnicodeAndQuotedDescriptions() throws IOException {
        var account = new AccountId(UUID.randomUUID());
        var category = new CategoryId(UUID.randomUUID());
        var date = LocalDate.of(2026, 1, 1);
        var description = "=1, \"Café\" \\ thé";
        var income = new TransactionView(
                UUID.randomUUID(),
                account,
                Money.of("9007199254740993.010", "KWD"),
                TransactionEntryKind.INCOME,
                Optional.of(category),
                date,
                Instant.EPOCH,
                new TransactionDescription(description));
        var transfer = new TransactionView(
                UUID.randomUUID(),
                account,
                Money.of("12", "XOF"),
                TransactionEntryKind.TRANSFER_OUT,
                Optional.empty(),
                date,
                Instant.EPOCH,
                TransactionDescription.empty());
        var writer = new StringWriter();
        new TransactionJsonWriter().write(writer, List.of(income, transfer));

        try (var parser = new JsonFactory().createParser(writer.toString())) {
            assertThat(parser.nextToken()).isEqualTo(JsonToken.START_ARRAY);
            assertThat(parser.nextToken()).isEqualTo(JsonToken.START_OBJECT);
            Map<String, String> fields = new LinkedHashMap<>();
            while (parser.nextToken() == JsonToken.FIELD_NAME) {
                var name = parser.currentName();
                assertThat(parser.nextToken()).isEqualTo(JsonToken.VALUE_STRING);
                fields.put(name, parser.getText());
            }
            assertThat(fields)
                    .containsExactlyInAnyOrderEntriesOf(Map.of(
                            "id",
                            income.id().toString(),
                            "account_id",
                            account.value().toString(),
                            "date",
                            "2026-01-01",
                            "kind",
                            "INCOME",
                            "category_id",
                            category.value().toString(),
                            "amount",
                            "9007199254740993.010",
                            "currency",
                            "KWD",
                            "description",
                            description));
            assertThat(parser.currentToken()).isEqualTo(JsonToken.END_OBJECT);
            assertThat(parser.nextToken()).isEqualTo(JsonToken.START_OBJECT);
            boolean hasNullCategory = false;
            while (parser.nextToken() == JsonToken.FIELD_NAME) {
                var name = parser.currentName();
                var value = parser.nextToken();
                if (name.equals("category_id")) {
                    assertThat(value).isEqualTo(JsonToken.VALUE_NULL);
                    hasNullCategory = true;
                }
            }
            assertThat(hasNullCategory).isTrue();
            assertThat(parser.currentToken()).isEqualTo(JsonToken.END_OBJECT);
            assertThat(parser.nextToken()).isEqualTo(JsonToken.END_ARRAY);
            assertThat(parser.nextToken()).isNull();
        }
    }
}
