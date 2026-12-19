ALTER TABLE ont_aip_eval_suite_run ADD COLUMN full_suite boolean;
COMMENT ON COLUMN ont_aip_eval_suite_run.full_suite IS '是否运行当前修订的全部目标和用例，历史执行范围无法确认时为空';

-- 只从仍可核验的当前修订恢复覆盖范围。仅有一例时无法区分单例调试和整套运行。
UPDATE ont_aip_eval_suite_run r
SET full_suite = (
    SELECT count(DISTINCT (item->'target', item->>'caseNumber')) =
        jsonb_array_length(s.definition->'targets') * jsonb_array_length(s.definition->'cases')
    FROM jsonb_array_elements(r.results) item
)
FROM ont_aip_eval_suite s
WHERE s.id = r.suite_id AND s.version = r.version AND s.deleted_at IS NULL
    AND jsonb_array_length(s.definition->'cases') > 1;

CREATE INDEX ont_aip_eval_suite_full_run ON ont_aip_eval_suite_run(suite_id, version, started_at DESC, id DESC)
    WHERE full_suite;
