package io.github.student.agile.resource.service.csv;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvWriterTest {

    @Test
    void escape_plainValue_isNotQuoted() {
        assertThat(CsvWriter.escape("Sprint 1")).isEqualTo("Sprint 1");
    }

    @Test
    void escape_valueWithDelimiter_isQuoted() {
        assertThat(CsvWriter.escape("Sprint 1, part A")).isEqualTo("\"Sprint 1, part A\"");
    }

    @Test
    void escape_valueWithQuote_doublesQuoteAndWrapsInQuotes() {
        assertThat(CsvWriter.escape("The \"big\" sprint")).isEqualTo("\"The \"\"big\"\" sprint\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"line1\nline2", "line1\r\nline2", "line1\rline2"})
    void escape_valueWithLineBreak_isQuoted(String raw) {
        assertThat(CsvWriter.escape(raw)).isEqualTo("\"" + raw + "\"");
    }

    @Test
    void escape_onlyQuote_isEscaped() {
        assertThat(CsvWriter.escape("\"")).isEqualTo("\"\"\"\"");
    }

    @Test
    void escape_nullAndEmpty_becomeEmptyField() {
        assertThat(CsvWriter.escape(null)).isEmpty();
        assertThat(CsvWriter.escape("")).isEmpty();
    }

    @Test
    void escape_polishCharacters_areKeptAsIs() {
        assertThat(CsvWriter.escape("Zażółć gęślą jaźń")).isEqualTo("Zażółć gęślą jaźń");
    }

    @Test
    void writeRow_joinsFieldsWithCommaAndEndsWithCrlf() {
        String csv = new CsvWriter()
                .writeRow(List.of("a", "b", "c"))
                .writeRow(List.of("1", "2", "3"))
                .build();

        assertThat(csv).isEqualTo("a,b,c\r\n1,2,3\r\n");
    }

    @Test
    void writeRow_nullFieldsProduceEmptyColumnsAndKeepColumnCount() {
        String csv = new CsvWriter().writeRow(Arrays.asList("1", null, null, "4")).build();

        assertThat(csv).isEqualTo("1,,,4\r\n");
    }

    @Test
    void writeRow_mixedEscaping_producesValidRow() {
        String csv = new CsvWriter().writeRow(List.of("7", "A, \"B\"\nC", "x")).build();

        assertThat(csv).isEqualTo("7,\"A, \"\"B\"\"\nC\",x\r\n");
    }

    @Test
    void build_withoutRows_returnsEmptyString() {
        assertThat(new CsvWriter().build()).isEmpty();
    }
}