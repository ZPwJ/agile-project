package io.github.student.agile.export;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.CSV_ROW_SIZE_MISMATCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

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
    @DisplayName("given a text cell starting with tab, when writing csv, then prefixes the cell with an apostrophe")
    void shouldNeutralizeFormulaWhenTextStartsWithTab() {
        List<List<Object>> rows = List.of(List.of("\t=1+2", 8));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n'\t=1+2,8\r\n");
    }

    @Test
    @DisplayName("given a text cell starting with carriage return, when writing csv, then prefixes the cell with an apostrophe and quotes it")
    void shouldNeutralizeAndQuoteFormulaWhenTextStartsWithCarriageReturn() {
        List<List<Object>> rows = List.of(List.of("\r=1+2", 8));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n\"'\r=1+2\",8\r\n");
    }

    @Test
    @DisplayName("given a negative number cell, when writing csv, then writes the number without formula neutralization")
    void shouldKeepNegativeNumberWhenCellIsNumeric() {
        List<List<Object>> rows = List.of(List.of("Scope change", -3));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\nScope change,-3\r\n");
    }

    @Test
    @DisplayName("given a text cell with formula prefix and a comma, when writing csv, then neutralizes the formula and quotes the whole cell")
    void shouldQuoteNeutralizedFormulaWhenFormulaContainsComma() {
        List<List<Object>> rows = List.of(List.of("=1,2", 8));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\n\"'=1,2\",8\r\n");
    }

    @Test
    @DisplayName("given a header starting with formula prefix, when writing csv, then prefixes the header with an apostrophe")
    void shouldNeutralizeFormulaWhenHeaderStartsWithFormulaPrefix() {
        List<String> headers = List.of("=Name", "Points");

        String csv = csvWriter.write(headers, List.of());

        assertThat(csv).isEqualTo("'=Name,Points\r\n");
    }

    @Test
    @DisplayName("given a date time cell with fraction of second, when writing csv, then writes ISO offset date time truncated to seconds")
    void shouldWriteIsoOffsetDateTimeTruncatedToSecondsWhenCellIsZonedDateTime() {
        ZonedDateTime closedAt = ZonedDateTime.of(2026, 12, 2, 10, 15, 30, 123_000_000, ZoneOffset.ofHours(1));
        List<List<Object>> rows = List.of(List.of("Login form", closedAt));

        String csv = csvWriter.write(HEADERS, rows);

        assertThat(csv).isEqualTo("Name,Points\r\nLogin form,2026-12-02T10:15:30+01:00\r\n");
    }

    @Test
    @DisplayName("given a row with fewer cells than headers, when writing csv, then throws exception about row size mismatch")
    void shouldThrowExceptionWhenRowHasFewerCellsThanHeaders() {
        List<List<Object>> rows = List.of(List.of("Login form"));

        Throwable thrown = catchThrowable(() -> csvWriter.write(HEADERS, rows));

        assertThat(thrown)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(CSV_ROW_SIZE_MISMATCH);
    }

    @Test
    @DisplayName("given a row with more cells than headers, when writing csv, then throws exception about row size mismatch")
    void shouldThrowExceptionWhenRowHasMoreCellsThanHeaders() {
        List<List<Object>> rows = List.of(List.of("Login form", 5, "extra"));

        Throwable thrown = catchThrowable(() -> csvWriter.write(HEADERS, rows));

        assertThat(thrown)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(CSV_ROW_SIZE_MISMATCH);
    }
}
