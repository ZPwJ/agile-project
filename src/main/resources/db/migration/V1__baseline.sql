CREATE SEQUENCE backlog_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE comments_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE dod_rule_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE issue_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE issue_priority_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE issue_status_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE issue_type_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE project_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE sprint_seq START WITH 1 INCREMENT BY 50;

CREATE TABLE issue_status (
    statusid INTEGER NOT NULL,
    status_name VARCHAR(255),
    CONSTRAINT pk_issue_status PRIMARY KEY (statusid),
    CONSTRAINT ck_issue_status_name CHECK (status_name IN ('TO_DO', 'IN_PROGRESS', 'CODE_REVIEW', 'IN_TESTS', 'DONE'))
);

CREATE TABLE issue_type (
    issue_typeid INTEGER NOT NULL,
    type VARCHAR(255),
    CONSTRAINT pk_issue_type PRIMARY KEY (issue_typeid),
    CONSTRAINT ck_issue_type_type CHECK (type IN ('USER_STORY', 'BUG', 'TO_DO', 'AOA'))
);

CREATE TABLE issue_priority (
    issue_priorityid INTEGER NOT NULL,
    priority VARCHAR(255),
    CONSTRAINT pk_issue_priority PRIMARY KEY (issue_priorityid),
    CONSTRAINT ck_issue_priority_priority CHECK (priority IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW', 'TRIVIAL'))
);

CREATE TABLE backlog (
    backlogid INTEGER NOT NULL,
    created_by VARCHAR(255),
    created_date TIMESTAMP(6),
    last_modified_by VARCHAR(255),
    last_modified_date TIMESTAMP(6),
    CONSTRAINT pk_backlog PRIMARY KEY (backlogid)
);

CREATE TABLE project (
    projectid INTEGER NOT NULL,
    created_by VARCHAR(255),
    created_date TIMESTAMP(6),
    last_modified_by VARCHAR(255),
    last_modified_date TIMESTAMP(6),
    description VARCHAR(255),
    name VARCHAR(255),
    project_goal VARCHAR(255),
    project_owner VARCHAR(255),
    backlogid INTEGER,
    CONSTRAINT pk_project PRIMARY KEY (projectid),
    CONSTRAINT uk_project_backlogid UNIQUE (backlogid),
    CONSTRAINT fk_project_backlog FOREIGN KEY (backlogid) REFERENCES backlog (backlogid)
);

CREATE TABLE users (
    project_id INTEGER NOT NULL,
    userids VARCHAR(255),
    CONSTRAINT fk_users_project FOREIGN KEY (project_id) REFERENCES project (projectid)
);

CREATE TABLE commitment_rule (
    id INTEGER NOT NULL,
    rule VARCHAR(255),
    CONSTRAINT pk_commitment_rule PRIMARY KEY (id)
);

CREATE TABLE project_dod (
    project_projectid INTEGER NOT NULL,
    dod_id INTEGER NOT NULL,
    CONSTRAINT pk_project_dod PRIMARY KEY (project_projectid, dod_id),
    CONSTRAINT uk_project_dod_dod_id UNIQUE (dod_id),
    CONSTRAINT fk_project_dod_project FOREIGN KEY (project_projectid) REFERENCES project (projectid),
    CONSTRAINT fk_project_dod_rule FOREIGN KEY (dod_id) REFERENCES commitment_rule (id)
);

CREATE TABLE sprint (
    sprintid INTEGER NOT NULL,
    created_by VARCHAR(255),
    created_date TIMESTAMP(6),
    last_modified_by VARCHAR(255),
    last_modified_date TIMESTAMP(6),
    active BOOLEAN,
    is_done BOOLEAN,
    name VARCHAR(255),
    sprint_goal VARCHAR(255),
    start_date TIMESTAMP(6) WITH TIME ZONE,
    projectid INTEGER NOT NULL,
    CONSTRAINT pk_sprint PRIMARY KEY (sprintid),
    CONSTRAINT fk_sprint_project FOREIGN KEY (projectid) REFERENCES project (projectid)
);

CREATE TABLE issue (
    issueid INTEGER NOT NULL,
    created_by VARCHAR(255),
    created_date TIMESTAMP(6),
    last_modified_by VARCHAR(255),
    last_modified_date TIMESTAMP(6),
    assigneeid VARCHAR(255),
    description VARCHAR(255),
    estimation INTEGER,
    name VARCHAR(255),
    projectid INTEGER,
    reporterid VARCHAR(255),
    issue_priorityid INTEGER,
    issue_statusid INTEGER,
    issue_typeid INTEGER,
    sprintid INTEGER,
    CONSTRAINT pk_issue PRIMARY KEY (issueid),
    CONSTRAINT fk_issue_priority FOREIGN KEY (issue_priorityid) REFERENCES issue_priority (issue_priorityid),
    CONSTRAINT fk_issue_status FOREIGN KEY (issue_statusid) REFERENCES issue_status (statusid),
    CONSTRAINT fk_issue_type FOREIGN KEY (issue_typeid) REFERENCES issue_type (issue_typeid),
    CONSTRAINT fk_issue_sprint FOREIGN KEY (sprintid) REFERENCES sprint (sprintid)
);

CREATE TABLE backlog_issues (
    backlog_backlogid INTEGER NOT NULL,
    issues_issueid INTEGER NOT NULL,
    CONSTRAINT pk_backlog_issues PRIMARY KEY (backlog_backlogid, issues_issueid),
    CONSTRAINT uk_backlog_issues_issue UNIQUE (issues_issueid),
    CONSTRAINT fk_backlog_issues_backlog FOREIGN KEY (backlog_backlogid) REFERENCES backlog (backlogid),
    CONSTRAINT fk_backlog_issues_issue FOREIGN KEY (issues_issueid) REFERENCES issue (issueid)
);

CREATE TABLE comments (
    commentid INTEGER NOT NULL,
    created_by VARCHAR(255),
    created_date TIMESTAMP(6),
    last_modified_by VARCHAR(255),
    last_modified_date TIMESTAMP(6),
    body VARCHAR(255),
    CONSTRAINT pk_comments PRIMARY KEY (commentid)
);

CREATE TABLE issue_comments (
    issue_issueid INTEGER NOT NULL,
    comments_commentid INTEGER NOT NULL,
    CONSTRAINT pk_issue_comments PRIMARY KEY (issue_issueid, comments_commentid),
    CONSTRAINT uk_issue_comments_comment UNIQUE (comments_commentid),
    CONSTRAINT fk_issue_comments_issue FOREIGN KEY (issue_issueid) REFERENCES issue (issueid),
    CONSTRAINT fk_issue_comments_comment FOREIGN KEY (comments_commentid) REFERENCES comments (commentid)
);

INSERT INTO issue_status (statusid, status_name) VALUES
    (1, 'TO_DO'),
    (2, 'IN_PROGRESS'),
    (3, 'CODE_REVIEW'),
    (4, 'IN_TESTS'),
    (5, 'DONE');

INSERT INTO issue_type (issue_typeid, type) VALUES
    (1, 'USER_STORY'),
    (2, 'BUG'),
    (3, 'TO_DO'),
    (4, 'AOA');

INSERT INTO issue_priority (issue_priorityid, priority) VALUES
    (1, 'CRITICAL'),
    (2, 'HIGH'),
    (3, 'MEDIUM'),
    (4, 'LOW'),
    (5, 'TRIVIAL');
