-- Fixed negative IDs keep the demo outside Hibernate's positive sequence ranges.
BEGIN;

INSERT INTO backlog (backlogid) VALUES (-110) ON CONFLICT (backlogid) DO NOTHING;

INSERT INTO project (projectid, backlogid, name, description, project_owner)
VALUES (-110, -110, 'Sprint analytics demo', 'Deterministic demo dataset', 'developer@agile.local')
ON CONFLICT (projectid) DO NOTHING;

-- Project lists show only projects of their members, so the owner is added as one.
INSERT INTO users (project_id, userids)
SELECT -110, 'developer@agile.local'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE project_id = -110 AND userids = 'developer@agile.local');

INSERT INTO sprint (sprintid, projectid, name, start_date, started_at, ended_at, active, is_done)
VALUES
    (-1101, -110, 'Scope changes, "November"', '2026-11-02 09:00:00+00', '2026-11-02 09:00:00+00', '2026-11-06 16:00:00+00', false, true),
    (-1102, -110, 'All work completed', '2026-11-09 09:00:00+00', '2026-11-09 09:00:00+00', '2026-11-13 16:00:00+00', false, true),
    (-1103, -110, 'Work carried over', '2026-11-16 09:00:00+00', '2026-11-16 09:00:00+00', '2026-11-20 16:00:00+00', false, true)
ON CONFLICT (sprintid) DO NOTHING;

-- Finished sprints have no attached issues. Unfinished and removed work has status TO_DO.
INSERT INTO issue (issueid, projectid, name, estimation, reporterid, issue_statusid, issue_typeid, issue_priorityid)
VALUES
    (-11001, -110, 'Implement report view', 5, 'developer@agile.local', 5, 1, 3),
    (-11002, -110, 'Review report copy', NULL, 'developer@agile.local', 5, 3, 3),
    (-11003, -110, 'Defer notification controls', 3, 'developer@agile.local', 1, 1, 4),
    (-11004, -110, 'Add a download link', 8, 'developer@agile.local', 1, 1, 3),
    (-11005, -110, 'Add a chart legend', 2, 'developer@agile.local', 5, 1, 3),
    (-11006, -110, 'Improve the date picker', 13, 'developer@agile.local', 1, 1, 3)
ON CONFLICT (issueid) DO NOTHING;

INSERT INTO backlog_issues (backlog_backlogid, issues_issueid)
VALUES (-110, -11001), (-110, -11002), (-110, -11003),
       (-110, -11004), (-110, -11005), (-110, -11006)
ON CONFLICT (backlog_backlogid, issues_issueid) DO NOTHING;

INSERT INTO sprint_issue_event (sprint_issue_eventid, sprintid, issueid, type, estimation, occurred_at)
VALUES
    (-11010, -1101, -11003, 'COMMITTED', 3, '2026-11-02 09:00:00+00'),
    (-11009, -1101, -11002, 'COMMITTED', NULL, '2026-11-02 09:00:00+00'),
    (-11008, -1101, -11001, 'COMMITTED', 5, '2026-11-02 09:00:00+00'),
    (-11007, -1101, -11004, 'ADDED', 8, '2026-11-03 10:00:00+00'),
    (-11006, -1101, -11003, 'REMOVED', 3, '2026-11-04 11:00:00+00'),
    (-11005, -1101, -11001, 'COMPLETED', 5, '2026-11-05 12:00:00+00'),
    (-11004, -1101, -11002, 'COMPLETED', NULL, '2026-11-06 13:00:00+00'),
    (-11003, -1102, -11005, 'COMMITTED', 2, '2026-11-09 09:00:00+00'),
    (-11002, -1102, -11005, 'COMPLETED', 2, '2026-11-11 12:00:00+00'),
    (-11001, -1103, -11006, 'COMMITTED', 13, '2026-11-16 09:00:00+00')
ON CONFLICT (sprint_issue_eventid) DO NOTHING;

COMMIT;
