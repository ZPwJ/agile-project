DROP TABLE IF EXISTS public.issue_history;
DROP SEQUENCE IF EXISTS public.issue_history_seq;

CREATE TABLE public.revinfo (
    rev integer NOT NULL,
    revtstmp bigint,
    changed_at timestamp(6) with time zone NOT NULL
);

CREATE SEQUENCE public.revinfo_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER TABLE ONLY public.revinfo
    ADD CONSTRAINT revinfo_pkey PRIMARY KEY (rev);

CREATE TABLE public.issue_aud (
    issueid integer NOT NULL,
    rev integer NOT NULL,
    revtype smallint,
    estimation integer,
    sprintid integer,
    issue_statusid integer
);

ALTER TABLE ONLY public.issue_aud
    ADD CONSTRAINT issue_aud_pkey PRIMARY KEY (issueid, rev);

ALTER TABLE ONLY public.issue_aud
    ADD CONSTRAINT fk_issue_aud_revinfo FOREIGN KEY (rev) REFERENCES public.revinfo(rev);

CREATE INDEX idx_issue_aud_sprint_rev ON public.issue_aud(sprintid, rev);