package io.github.student.agile.analytics;

import java.util.List;

/**
 * History of every issue that was ever in a sprint, oldest change first.
 * Kept apart from {@link SprintAnalyticsServiceImpl} so the metric calculations can be unit-tested without a database.
 */
interface SprintHistoryReader {

    List<IssueSnapshot> load(Integer sprintId);
}
