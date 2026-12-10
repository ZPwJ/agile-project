ALTER TABLE public.issue
    ADD COLUMN estimation_unit varchar(32);

UPDATE public.issue
SET estimation_unit = 'STORY_POINTS'
WHERE estimation IS NOT NULL;

ALTER TABLE public.issue_aud
    ADD COLUMN estimation_unit varchar(32);

UPDATE public.issue_aud
SET estimation_unit = 'STORY_POINTS'
WHERE estimation IS NOT NULL;