package io.github.bambino48.financecli.adapter.out.file;

import io.github.bambino48.financecli.adapter.OutputText;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import java.io.IOException;
import java.io.Writer;
import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.commons.csv.CSVFormat;

public final class TransactionCsvWriter {
    private static final Pattern FORMULA = Pattern.compile("^[\\p{Z}\\p{M}]*[=+@-]");
    private static final CSVFormat FORMAT = CSVFormat.RFC4180
            .builder()
            .setHeader("id", "account_id", "date", "kind", "category_id", "amount", "currency", "description")
            .get();

    public void write(Writer writer, List<TransactionView> entries) throws IOException {
        var csv = FORMAT.print(writer);
        for (var entry : entries) {
            csv.printRecord(
                    entry.id(),
                    entry.accountId().value(),
                    entry.occurredOn(),
                    entry.kind(),
                    entry.categoryId().map(id -> id.value().toString()).orElse(""),
                    entry.amount().amount().toPlainString(),
                    entry.amount().currency().getCurrencyCode(),
                    safeText(entry.description().value()));
        }
        csv.flush();
    }

    private static String safeText(String value) {
        String text = OutputText.replaceControls(value, ' ');
        String probe = Normalizer.normalize(text, Normalizer.Form.NFKC);
        if (FORMULA.matcher(probe).find()) {
            return "'" + text;
        }
        return text;
    }
}
