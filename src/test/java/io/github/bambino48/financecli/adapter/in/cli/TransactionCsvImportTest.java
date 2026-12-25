package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.domain.model.Money;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TransactionCsvImportTest {
    private static final String HEADER = "kind,category,amount,currency,date,description\n";

    @TempDir
    Path directory;

    @Test
    void importsUtf8BomAndQuotedFieldsWithExactAmounts() throws IOException {
        var rows = TransactionCsvImport.read(
                write("\uFEFF" + HEADER + "EXPENSE,\"Café, snack\",1.125,KWD,2028-02-29,\"Quoted \"\"note\"\"\"\n"));
        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.category().value()).isEqualTo("Café, snack");
            assertThat(row.amount()).isEqualTo(Money.of("1.125", "KWD"));
            assertThat(row.description().value()).isEqualTo("Quoted \"note\"");
        });
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "TRANSFER,Food,1,XOF,2028-02-29,private-marker\n",
                "EXPENSE,Food,1.1,XOF,2028-02-29,private-marker\n",
                "EXPENSE,Food,1,XOF,2027-02-29,private-marker\n",
                "EXPENSE,Food,1,XOF,0000-01-01,private-marker\n",
                "EXPENSE,Food,1,XOF,2028-01-01\n",
                "EXPENSE,Food,1,XOF,2028-01-01,\"private-marker\ncontinued\"\n",
                "EXPENSE,Food,1,XOF,2028-01-01,\u200Eprivate-marker\n",
                "EXPENSE,Food,1,XOF,2028-01-01,private\u2028marker\n",
                "EXPENSE,Food,1,XOF,2028-01-01,private\u2029marker\n",
                "EXPENSE,Food,1,XOF,2028-1-01,private-marker\n",
                "EXPENSE,Food,12345678901234567890123456789012345678901,XOF,2028-01-01,private-marker\n"
            })
    void rejectsInvalidRecordsWithoutPrintingInput(String record) throws IOException {
        var path = write(HEADER + record);
        assertThatThrownBy(() -> TransactionCsvImport.read(path))
                .isInstanceOf(CliErrors.InputException.class)
                .hasMessage("Invalid CSV record 2.");
    }

    @Test
    void enforcesResourceLimitsAndStrictFileFormat() throws IOException {
        reject(directory, "regular file");
        reject(write(""), "Expected CSV header");
        reject(write("bad,header\n"), "Expected CSV header");
        reject(write(HEADER), "no transactions");
        reject(write(HEADER + "INCOME,Salary,1,XOF,2028-01-01,\n".repeat(1001)), "exceeds 1000");
        reject(write("x".repeat(1024 * 1024 + 1)), "exceeds 1 MiB");
        reject(write(HEADER + "INCOME,Salary,1,XOF,2028-01-01,\"unterminated"), "well formed");
        reject(Files.write(directory.resolve("bad.csv"), new byte[] {(byte) 0xff}), "valid UTF-8");
    }

    private Path write(String content) throws IOException {
        return Files.writeString(directory.resolve("input.csv"), content);
    }

    private static void reject(Path file, String message) {
        assertThatThrownBy(() -> TransactionCsvImport.read(file))
                .isInstanceOf(CliErrors.InputException.class)
                .hasMessageContaining(message);
    }
}
