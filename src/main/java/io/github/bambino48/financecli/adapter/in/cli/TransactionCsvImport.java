package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

final class TransactionCsvImport {
    private static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_ROWS = 1000;
    private static final List<String> HEADER = List.of("kind", "category", "amount", "currency", "date", "description");

    private TransactionCsvImport() {}

    static List<Row> read(Path input) {
        if (!Files.isRegularFile(input, LinkOption.NOFOLLOW_LINKS)) {
            throw new CliErrors.InputException("CSV input must be a regular file.");
        }
        try (var stream = Files.newInputStream(input, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = stream.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) {
                throw new CliErrors.InputException("CSV input exceeds 1 MiB.");
            }
            var content = StandardCharsets.UTF_8
                    .newDecoder()
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
            return parse(content.startsWith("\uFEFF") ? content.substring(1) : content);
        } catch (IOException | java.io.UncheckedIOException exception) {
            throw new CliErrors.InputException("CSV input must be readable, valid UTF-8 and well formed.");
        }
    }

    private static List<Row> parse(String content) throws IOException {
        try (var parser = CSVParser.parse(content, CSVFormat.RFC4180)) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(HEADER)) {
                throw new CliErrors.InputException(
                        "Expected CSV header kind,category,amount,currency,date,description.");
            }
            var rows = new ArrayList<Row>();
            while (records.hasNext()) {
                if (rows.size() == MAX_ROWS) {
                    throw new CliErrors.InputException("CSV input exceeds 1000 transactions.");
                }
                rows.add(readRow(records.next()));
            }
            if (rows.isEmpty()) {
                throw new CliErrors.InputException("CSV input contains no transactions.");
            }
            return List.copyOf(rows);
        }
    }

    private static Row readRow(CSVRecord record) {
        try {
            if (record.size() != HEADER.size()
                    || record.get(2).length() > 40
                    || record.toList().stream()
                            .anyMatch(value -> value.codePoints()
                                    .anyMatch(code -> Character.isISOControl(code)
                                            || Character.getType(code) == Character.FORMAT))
                    || !record.get(4).matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                throw new IllegalArgumentException();
            }
            var date = LocalDate.parse(record.get(4));
            if (date.getYear() == 0) {
                throw new IllegalArgumentException();
            }
            return new Row(
                    record.getRecordNumber(),
                    TransactionKind.valueOf(record.get(0)),
                    new CategoryName(record.get(1)),
                    RecordTransactionCliCommand.parseMoney(record.get(2), record.get(3)),
                    date,
                    new TransactionDescription(record.get(5)));
        } catch (IllegalArgumentException | java.time.DateTimeException exception) {
            throw new CliErrors.InputException("Invalid CSV record " + record.getRecordNumber() + ".");
        }
    }

    record Row(
            long number,
            TransactionKind kind,
            CategoryName category,
            Money amount,
            LocalDate date,
            TransactionDescription description) {}
}
