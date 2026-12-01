CREATE TABLE public.issue_history (
    id integer NOT NULL,
    issue_id integer NOT NULL,
    sprint_id integer,
    status_id integer,
    estimation integer,
    changed_at timestamp(6) with time zone NOT NULL
);

CREATE SEQUENCE public.issue_history_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER TABLE ONLY public.issue_history
    ADD CONSTRAINT issue_history_pkey PRIMARY KEY (id);

CREATE INDEX idx_issue_history_sprint_changed ON public.issue_history(sprint_id, changed_at);
CREATE INDEX idx_issue_history_issue_changed ON public.issue_history(issue_id, changed_at);