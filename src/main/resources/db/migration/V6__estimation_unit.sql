UPDATE public.issue
SET estimation = 0
WHERE estimation < 0;

ALTER TABLE public.issue
    ADD COLUMN estimation_unit varchar(32);

UPDATE public.issue
SET estimation_unit = 'STORY_POINTS'
WHERE estimation IS NOT NULL;

ALTER TABLE public.issue
    ADD CONSTRAINT chk_issue_estimation_non_negative
    CHECK (estimation IS NULL OR estimation >= 0);

ALTER TABLE public.issue
    ADD CONSTRAINT chk_issue_estimation_unit_consistency
    CHECK ((estimation IS NULL) = (estimation_unit IS NULL));

UPDATE public.issue_aud
SET estimation = 0
WHERE estimation < 0;

ALTER TABLE public.issue_aud
    ADD COLUMN estimation_unit varchar(32);

UPDATE public.issue_aud
SET estimation_unit = 'STORY_POINTS'
WHERE estimation IS NOT NULL;

ALTER TABLE public.issue_aud
    ADD CONSTRAINT chk_issue_aud_estimation_non_negative
    CHECK (estimation IS NULL OR estimation >= 0);

ALTER TABLE public.issue_aud
    ADD CONSTRAINT chk_issue_aud_estimation_unit_consistency
    CHECK ((estimation IS NULL) = (estimation_unit IS NULL));