package io.github.student.agile.resource.analytics;

import lombok.Value;

/**
 * CSV file with the sprint comparison, ready to be sent by the export endpoint (WF-7).
 *
 * <p>A class instead of a record, because a record compares {@code byte[]} by reference;
 * Lombok's {@code @Value} compares the content.</p>
 */
@Value
public class SprintComparisonCsvFile {

    /** File name for the {@code Content-Disposition} header, ASCII only. */
    String fileName;

    /** File content: UTF-8 with a byte order mark. */
    byte[] content;
}
