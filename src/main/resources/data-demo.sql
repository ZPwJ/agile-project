-- Docker Compose demo data. One statement keeps the project and its history atomic.
-- Reserve IDs through the Hibernate sequences so normal inserts can continue.
WITH demo_backlog AS (
    INSERT INTO backlog (backlogid)
    SELECT nextval('backlog_seq')
    WHERE NOT EXISTS (
        SELECT 1 FROM project
        WHERE name = '[Demo] Sprint analytics' AND project_owner = 'admin@agile.local'
    )
    RETURNING backlogid
),
demo_project AS (
    INSERT INTO project (projectid, name, description, project_goal, project_owner, backlogid)
    SELECT nextval('project_seq'), '[Demo] Sprint analytics',
           'Sample data for Swagger analytics requests', 'Compare sprint delivery',
           'admin@agile.local', backlogid
    FROM demo_backlog
    RETURNING projectid, backlogid, project_owner
),
demo_member AS (
    INSERT INTO users (project_id, userids)
    SELECT projectid, project_owner FROM demo_project
),
demo_date AS (
    SELECT date_trunc('day', current_timestamp, 'UTC') AS today
),
demo_sprints AS (
    INSERT INTO sprint (sprintid, projectid, name, start_date, end_date, active, is_done, final_snapshot_recorded_at)
    SELECT nextval('sprint_seq'), p.projectid, data.name,
           d.today - data.started_days_ago * interval '1 day',
           d.today - data.ended_days_ago * interval '1 day',
           data.ended_days_ago IS NULL, data.ended_days_ago IS NOT NULL,
           d.today - data.ended_days_ago * interval '1 day'
    FROM demo_project p
    CROSS JOIN demo_date d
    CROSS JOIN (VALUES
        ('Demo Sprint 1', 20, 15),
        ('Demo Sprint 2', 12, 7),
        ('Demo Sprint 3 - active', 4, NULL)
    ) AS data(name, started_days_ago, ended_days_ago)
    RETURNING sprintid, projectid, name, start_date, end_date, is_done
),
issue_data AS MATERIALIZED (
    SELECT nextval('issue_seq') AS issueid, s.*,
           data.issue_name, data.points, data.added_on_day,
           s.start_date + data.completed_on_day * interval '1 day' + interval '12 hours' AS completed_at
    FROM demo_sprints s
    JOIN (VALUES
        ('Demo Sprint 1', 'Prepare backlog',         5,    0, 1),
        ('Demo Sprint 1', 'Review sprint goals',     NULL, 0, 2),
        ('Demo Sprint 1', 'Document API responses',  3,    0, NULL),
        ('Demo Sprint 2', 'Add report filters',      8,    0, 2),
        ('Demo Sprint 2', 'Prepare CSV examples',    2,    1, 3),
        ('Demo Sprint 2', 'Update test fixtures',    3,    0, NULL),
        ('Demo Sprint 3 - active', 'Check Swagger',  3,    0, 1),
        ('Demo Sprint 3 - active', 'Review metrics', 5,    0, NULL),
        ('Demo Sprint 3 - active', 'Add edge cases', 2,    2, NULL)
    ) AS data(sprint_name, issue_name, points, added_on_day, completed_on_day)
        ON data.sprint_name = s.name
),
demo_issues AS (
    INSERT INTO issue (issueid, name, estimation, projectid, sprintid, issue_statusid, reporterid, completed_at)
    SELECT i.issueid, i.issue_name, i.points, i.projectid,
           CASE WHEN i.is_done THEN NULL ELSE i.sprintid END,
           CASE WHEN i.completed_at IS NOT NULL THEN 5 ELSE 1 END,
           p.project_owner, i.completed_at
    FROM issue_data i
    JOIN demo_project p USING (projectid)
    RETURNING issueid, projectid
),
demo_backlog_issues AS (
    INSERT INTO backlog_issues (backlog_backlogid, issues_issueid)
    SELECT p.backlogid, i.issueid
    FROM demo_issues i
    JOIN demo_project p USING (projectid)
),
demo_snapshots AS (
    INSERT INTO sprint_issue_snapshot
        (sprint_issue_snapshotid, sprint_id, issue_id, issue_name, estimation, completed, status_name, completed_at, snapshot_date)
    SELECT nextval('sprint_issue_snapshot_seq'), sprintid, issueid, issue_name, points,
           completed_at IS NOT NULL, CASE WHEN completed_at IS NOT NULL THEN 'DONE' ELSE 'TO_DO' END,
           completed_at, end_date
    FROM issue_data
    WHERE is_done
)
INSERT INTO sprint_scope_event (sprint_scope_eventid, sprint_id, issue_id, type, estimation, occurred_at)
SELECT nextval('sprint_scope_event_seq'), sprintid, issueid,
       CASE WHEN added_on_day = 0 THEN 'START' ELSE 'ADDED' END,
       COALESCE(points, 0), start_date + added_on_day * interval '1 day'
FROM issue_data;
