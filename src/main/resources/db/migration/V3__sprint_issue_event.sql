CREATE SEQUENCE sprint_issue_event_seq START WITH 1 INCREMENT BY 50;

CREATE TABLE sprint_issue_event (
    id INTEGER NOT NULL,
    sprint_id INTEGER NOT NULL,
    issue_id INTEGER NOT NULL,
    type VARCHAR(20) NOT NULL,
    estimation INTEGER,
    occurred_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX sprint_issue_event_sprint_idx ON sprint_issue_event (sprint_id, occurred_at, id);
