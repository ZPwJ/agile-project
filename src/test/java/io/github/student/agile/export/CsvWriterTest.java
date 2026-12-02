package io.github.student.agile.export;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvWriterTest {

    private static final List<String> HEADERS = List.of("Name", "Points");

    private final CsvWriter csvWriter = new CsvWriter();

    @Test
    @DisplayName("given headers and a plain row, when writing csv, then writes header line and row line separated by commas")
    void shouldWriteHeaderAndRowWhenRowHasPlainValues() {
        List<List<Object>> rows = List.of(List.of("Login form", 5));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\nLogin form,5\r\n");
    }

    @Test
    @DisplayName("given headers and no rows, when writing csv, then writes only the header line")
    void shouldWriteOnlyHeaderWhenRowsAreEmpty() {
        List<List<Object>> rows = List.of();

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n");
    }

    @Test
    @DisplayName("given a cell containing a comma, when writing csv, then wraps the cell in quotes")
    void shouldQuoteCellWhenValueContainsComma() {
        List<List<Object>> rows = List.of(List.of("Login, logout", 3));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n\"Login, logout\",3\r\n");
    }

    @Test
    @DisplayName("given a cell containing a quote, when writing csv, then wraps the cell in quotes and doubles the inner quote")
    void shouldQuoteAndDoubleInnerQuoteWhenValueContainsQuote() {
        List<List<Object>> rows = List.of(List.of("The \"Done\" column", 2));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n\"The \"\"Done\"\" column\",2\r\n");
    }

    @Test
    @DisplayName("given a cell containing a new line, when writing csv, then wraps the cell in quotes keeping the new line")
    void shouldQuoteCellWhenValueContainsNewLine() {
        List<List<Object>> rows = List.of(List.of("First line\nSecond line", 1));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n\"First line\nSecond line\",1\r\n");
    }

    @Test
    @DisplayName("given a cell containing comma, quote and new line at once, when writing csv, then quotes the whole cell and doubles the inner quotes")
    void shouldQuoteWholeCellAndDoubleInnerQuotesWhenValueContainsCommaQuoteAndNewLine() {
        List<List<Object>> rows = List.of(List.of("Login, \"fast\"\nlogout", 3));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n\"Login, \"\"fast\"\"\nlogout\",3\r\n");
    }

    @Test
    @DisplayName("given a row with a null cell, when writing csv, then writes an empty field keeping the column separator")
    void shouldWriteEmptyFieldWhenCellIsNull() {
        List<List<Object>> rows = List.of(Arrays.asList(null, 5));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n,5\r\n");
    }

    @Test
    @DisplayName("given a text cell starting with equals sign, when writing csv, then prefixes the cell with an apostrophe")
    void shouldNeutralizeFormulaWhenTextStartsWithEqualsSign() {
        List<List<Object>> rows = List.of(List.of("=SUM(A1:A2)", 8));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n'=SUM(A1:A2),8\r\n");
    }

    @Test
    @DisplayName("given a text cell starting with plus sign, when writing csv, then prefixes the cell with an apostrophe")
    void shouldNeutralizeFormulaWhenTextStartsWithPlusSign() {
        List<List<Object>> rows = List.of(List.of("+1+2", 8));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n'+1+2,8\r\n");
    }

    @Test
    @DisplayName("given a text cell starting with minus sign, when writing csv, then prefixes the cell with an apostrophe")
    void shouldNeutralizeFormulaWhenTextStartsWithMinusSign() {
        List<List<Object>> rows = List.of(List.of("-2+3", 8));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n'-2+3,8\r\n");
    }

    @Test
    @DisplayName("given a text cell starting with at sign, when writing csv, then prefixes the cell with an apostrophe")
    void shouldNeutralizeFormulaWhenTextStartsWithAtSign() {
        List<List<Object>> rows = List.of(List.of("@SUM(A1:A2)", 8));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n'@SUM(A1:A2),8\r\n");
    }

    @Test
    @DisplayName("given a negative number cell, when writing csv, then writes the number without formula neutralization")
    void shouldKeepNegativeNumberWhenCellIsNumeric() {
        List<List<Object>> rows = List.of(List.of("Scope change", -3));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\nScope change,-3\r\n");
    }
}
