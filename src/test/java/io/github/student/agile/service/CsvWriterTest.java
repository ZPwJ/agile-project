package io.github.student.agile.service;

import io.github.student.agile.resource.service.CsvWriter;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvWriterTest {

    @Test
    void plainValueIsWrittenAsIs() {
        assertEquals("Sprint 1", CsvWriter.escape("Sprint 1"));
    }

    @Test
    void valueWithCommaIsQuoted() {
        assertEquals("\"a,b\"", CsvWriter.escape("a,b"));
    }

    @Test
    void doubleQuoteIsDoubledInsideQuotes() {
        assertEquals("\"say \"\"hi\"\"\"", CsvWriter.escape("say \"hi\""));
        assertEquals("\"\"\"\"", CsvWriter.escape("\""));
    }

    @Test
    void lineBreaksAreKeptInsideQuotes() {
        assertEquals("\"line 1\nline 2\"", CsvWriter.escape("line 1\nline 2"));
        assertEquals("\"line 1\rline 2\"", CsvWriter.escape("line 1\rline 2"));
        assertEquals("\"line 1\r\nline 2\"", CsvWriter.escape("line 1\r\nline 2"));
    }

    @Test
    void nullAndEmptyGiveAnEmptyField() {
        assertEquals("", CsvWriter.escape(null));
        assertEquals("", CsvWriter.escape(""));
    }

    @Test
    void spacesAndOtherCharactersNeedNoQuotes() {
        assertEquals("  Sprint; zażółć '1'  ", CsvWriter.escape("  Sprint; zażółć '1'  "));
    }

    @Test
    void rowJoinsEscapedValuesAndEndsWithCrlf() {
        assertEquals("1,\"a,b\",,2026-11-01T08:00:00Z,5\r\n",
                CsvWriter.row(1, "a,b", null, Instant.parse("2026-11-01T08:00:00Z"), 5L));
    }
}
