-- 8 个用例，每例最多 3 次。保留历史数组及其原始顺序。
ALTER TABLE ont_aip_agent_eval_run DROP CONSTRAINT ont_aip_agent_eval_run_results_check,
    ADD CONSTRAINT ont_aip_agent_eval_run_results_check CHECK
    (jsonb_typeof(results) = 'array' AND jsonb_array_length(results) BETWEEN 1 AND 24);
