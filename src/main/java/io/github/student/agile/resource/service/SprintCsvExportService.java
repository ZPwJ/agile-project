package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintFilter;

public interface SprintCsvExportService {

    /** @return the sprint comparison of the project as UTF-8 CSV (RFC 4180), without a BOM */
    byte[] export(Integer projectID, SprintFilter filter);
}
