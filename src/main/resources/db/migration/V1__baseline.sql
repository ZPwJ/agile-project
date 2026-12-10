CREATE TABLE public.backlog (
    backlogid integer NOT NULL,
    created_by character varying(255),
    created_date timestamp(6) without time zone,
    last_modified_by character varying(255),
    last_modified_date timestamp(6) without time zone
);

CREATE TABLE public.backlog_issues (
    backlog_backlogid integer NOT NULL,
    issues_issueid integer NOT NULL
);

CREATE SEQUENCE public.backlog_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.comments (
    commentid integer NOT NULL,
    created_by character varying(255),
    created_date timestamp(6) without time zone,
    last_modified_by character varying(255),
    last_modified_date timestamp(6) without time zone,
    body character varying(255)
);

CREATE SEQUENCE public.comments_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.commitment_rule (
    id integer NOT NULL,
    rule character varying(255)
);

CREATE SEQUENCE public.dod_rule_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.issue (
    issueid integer NOT NULL,
    created_by character varying(255),
    created_date timestamp(6) without time zone,
    last_modified_by character varying(255),
    last_modified_date timestamp(6) without time zone,
    assigneeid character varying(255),
    description character varying(255),
    estimation integer,
    name character varying(255),
    projectid integer,
    reporterid character varying(255),
    issue_priorityid integer,
    issue_statusid integer,
    issue_typeid integer,
    sprintid integer
);

CREATE TABLE public.issue_comments (
    issue_issueid integer NOT NULL,
    comments_commentid integer NOT NULL
);

CREATE TABLE public.issue_priority (
    issue_priorityid integer NOT NULL,
    priority character varying(255),
    CONSTRAINT issue_priority_priority_check CHECK (((priority)::text = ANY ((ARRAY['CRITICAL'::character varying, 'HIGH'::character varying, 'MEDIUM'::character varying, 'LOW'::character varying, 'TRIVIAL'::character varying])::text[])))
);

CREATE SEQUENCE public.issue_priority_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE public.issue_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.issue_status (
    statusid integer NOT NULL,
    status_name character varying(255),
    CONSTRAINT issue_status_status_name_check CHECK (((status_name)::text = ANY ((ARRAY['TO_DO'::character varying, 'IN_PROGRESS'::character varying, 'CODE_REVIEW'::character varying, 'IN_TESTS'::character varying, 'DONE'::character varying])::text[])))
);

CREATE SEQUENCE public.issue_status_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.issue_type (
    issue_typeid integer NOT NULL,
    type character varying(255),
    CONSTRAINT issue_type_type_check CHECK (((type)::text = ANY ((ARRAY['USER_STORY'::character varying, 'BUG'::character varying, 'TO_DO'::character varying, 'AOA'::character varying])::text[])))
);

CREATE SEQUENCE public.issue_type_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.project (
    projectid integer NOT NULL,
    created_by character varying(255),
    created_date timestamp(6) without time zone,
    last_modified_by character varying(255),
    last_modified_date timestamp(6) without time zone,
    description character varying(255),
    name character varying(255),
    project_goal character varying(255),
    project_owner character varying(255),
    backlogid integer
);

CREATE TABLE public.project_dod (
    project_projectid integer NOT NULL,
    dod_id integer NOT NULL
);

CREATE SEQUENCE public.project_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.sprint (
    sprintid integer NOT NULL,
    created_by character varying(255),
    created_date timestamp(6) without time zone,
    last_modified_by character varying(255),
    last_modified_date timestamp(6) without time zone,
    active boolean,
    is_done boolean,
    name character varying(255),
    sprint_goal character varying(255),
    start_date timestamp(6) with time zone,
    projectid integer NOT NULL
);

CREATE SEQUENCE public.sprint_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.users (
    project_id integer NOT NULL,
    userids character varying(255)
);

ALTER TABLE ONLY public.backlog_issues
    ADD CONSTRAINT backlog_issues_pkey PRIMARY KEY (backlog_backlogid, issues_issueid);

ALTER TABLE ONLY public.backlog
    ADD CONSTRAINT backlog_pkey PRIMARY KEY (backlogid);

ALTER TABLE ONLY public.comments
    ADD CONSTRAINT comments_pkey PRIMARY KEY (commentid);

ALTER TABLE ONLY public.commitment_rule
    ADD CONSTRAINT commitment_rule_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.issue_comments
    ADD CONSTRAINT issue_comments_pkey PRIMARY KEY (issue_issueid, comments_commentid);

ALTER TABLE ONLY public.issue
    ADD CONSTRAINT issue_pkey PRIMARY KEY (issueid);

ALTER TABLE ONLY public.issue_priority
    ADD CONSTRAINT issue_priority_pkey PRIMARY KEY (issue_priorityid);

ALTER TABLE ONLY public.issue_status
    ADD CONSTRAINT issue_status_pkey PRIMARY KEY (statusid);

ALTER TABLE ONLY public.issue_type
    ADD CONSTRAINT issue_type_pkey PRIMARY KEY (issue_typeid);

ALTER TABLE ONLY public.project_dod
    ADD CONSTRAINT project_dod_pkey PRIMARY KEY (project_projectid, dod_id);

ALTER TABLE ONLY public.project
    ADD CONSTRAINT project_pkey PRIMARY KEY (projectid);

ALTER TABLE ONLY public.sprint
    ADD CONSTRAINT sprint_pkey PRIMARY KEY (sprintid);

ALTER TABLE ONLY public.backlog_issues
    ADD CONSTRAINT uk_ff94rnkojby2wdp8v0f2mt57k UNIQUE (issues_issueid);

ALTER TABLE ONLY public.project_dod
    ADD CONSTRAINT uk_o54x3ei39xt3s31rd73qwxbir UNIQUE (dod_id);

ALTER TABLE ONLY public.project
    ADD CONSTRAINT uk_opcd3vfjhmrul8kjpl8gg1cg1 UNIQUE (backlogid);

ALTER TABLE ONLY public.issue_comments
    ADD CONSTRAINT uk_q0eoc3jjo8bkplut517bqcnmu UNIQUE (comments_commentid);

ALTER TABLE ONLY public.issue
    ADD CONSTRAINT fk3agnicjgf5cict6ksjn2xiths FOREIGN KEY (issue_priorityid) REFERENCES public.issue_priority(issue_priorityid);

ALTER TABLE ONLY public.issue
    ADD CONSTRAINT fk3sv0raqn5k1yo7t4xxcngomd5 FOREIGN KEY (sprintid) REFERENCES public.sprint(sprintid);

ALTER TABLE ONLY public.backlog_issues
    ADD CONSTRAINT fk4c4tl4tnh7cyjdlnwk1x88m2k FOREIGN KEY (issues_issueid) REFERENCES public.issue(issueid);

ALTER TABLE ONLY public.sprint
    ADD CONSTRAINT fk61d3iyc99e50gv5h3dd5p3my9 FOREIGN KEY (projectid) REFERENCES public.project(projectid);

ALTER TABLE ONLY public.project_dod
    ADD CONSTRAINT fk6f092l9h36j818yypgw0ds171 FOREIGN KEY (dod_id) REFERENCES public.commitment_rule(id);

ALTER TABLE ONLY public.issue
    ADD CONSTRAINT fk6rcf90fqnple9d8nbtei6efqh FOREIGN KEY (issue_statusid) REFERENCES public.issue_status(statusid);

ALTER TABLE ONLY public.issue
    ADD CONSTRAINT fk9jcdxmxbisq18o9ekkolk2r4q FOREIGN KEY (issue_typeid) REFERENCES public.issue_type(issue_typeid);

ALTER TABLE ONLY public.backlog_issues
    ADD CONSTRAINT fkbf7yi8cjd9a1mxxxnhp1eqbbk FOREIGN KEY (backlog_backlogid) REFERENCES public.backlog(backlogid);

ALTER TABLE ONLY public.issue_comments
    ADD CONSTRAINT fkbjkgapra1spk802mbvv5sv2r9 FOREIGN KEY (issue_issueid) REFERENCES public.issue(issueid);

ALTER TABLE ONLY public.users
    ADD CONSTRAINT fkdbmgdlpkonl25aiqghmhywhlg FOREIGN KEY (project_id) REFERENCES public.project(projectid);

ALTER TABLE ONLY public.issue_comments
    ADD CONSTRAINT fkocs3wj81epw7qyxx1t48642xk FOREIGN KEY (comments_commentid) REFERENCES public.comments(commentid);

ALTER TABLE ONLY public.project
    ADD CONSTRAINT fktif0im17k8w2vp4wa2rbifcrc FOREIGN KEY (backlogid) REFERENCES public.backlog(backlogid);

ALTER TABLE ONLY public.project_dod
    ADD CONSTRAINT fktmsdh9j4hhpi82cknkekic1rv FOREIGN KEY (project_projectid) REFERENCES public.project(projectid);

-- Dane słownikowe przeniesione z data-prod.sql
INSERT INTO public.issue_status(statusid, status_name) VALUES (1, 'TO_DO') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_status(statusid, status_name) VALUES (2, 'IN_PROGRESS') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_status(statusid, status_name) VALUES (3, 'CODE_REVIEW') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_status(statusid, status_name) VALUES (4, 'IN_TESTS') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_status(statusid, status_name) VALUES (5, 'DONE') ON CONFLICT DO NOTHING;

INSERT INTO public.issue_type(issue_typeid, type) VALUES (1, 'USER_STORY') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_type(issue_typeid, type) VALUES (2, 'BUG') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_type(issue_typeid, type) VALUES (3, 'TO_DO') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_type(issue_typeid, type) VALUES (4, 'AOA') ON CONFLICT DO NOTHING;

INSERT INTO public.issue_priority(issue_priorityid, priority) VALUES (1, 'CRITICAL') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_priority(issue_priorityid, priority) VALUES (2, 'HIGH') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_priority(issue_priorityid, priority) VALUES (3, 'MEDIUM') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_priority(issue_priorityid, priority) VALUES (4, 'LOW') ON CONFLICT DO NOTHING;
INSERT INTO public.issue_priority(issue_priorityid, priority) VALUES (5, 'TRIVIAL') ON CONFLICT DO NOTHING;