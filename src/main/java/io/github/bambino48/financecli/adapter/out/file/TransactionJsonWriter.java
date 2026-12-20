package io.github.bambino48.financecli.adapter.out.file;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamWriteFeature;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import java.io.IOException;
import java.io.Writer;
import java.util.List;

public final class TransactionJsonWriter {
    private static final JsonFactory FACTORY =
            JsonFactory.builder().disable(StreamWriteFeature.AUTO_CLOSE_TARGET).build();

    public void write(Writer writer, List<TransactionView> entries) throws IOException {
        try (var json = FACTORY.createGenerator(writer)) {
            json.writeStartArray();
            for (var entry : entries) {
                json.writeStartObject();
                json.writeStringField("id", entry.id().toString());
                json.writeStringField("account_id", entry.accountId().value().toString());
                json.writeStringField("date", entry.occurredOn().toString());
                json.writeStringField("kind", entry.kind().name());
                json.writeStringField(
                        "category_id",
                        entry.categoryId().map(id -> id.value().toString()).orElse(null));
                json.writeStringField("amount", entry.amount().amount().toPlainString());
                json.writeStringField("currency", entry.amount().currency().getCurrencyCode());
                json.writeStringField("description", entry.description().value());
                json.writeEndObject();
            }
            json.writeEndArray();
        }
    }
}
