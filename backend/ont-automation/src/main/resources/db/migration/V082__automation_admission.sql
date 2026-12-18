ALTER TABLE ont_automation_run
    ADD COLUMN evaluated_at timestamptz,
    ADD COLUMN admitted_at timestamptz,
    ADD COLUMN sample_count bigint CHECK(sample_count >= 0);
COMMENT ON COLUMN ont_automation_run.evaluated_at IS '首次判定时间，重试复用原决定';
COMMENT ON COLUMN ont_automation_run.admitted_at IS '已通过触发条件和冷却窗口的执行起点';
COMMENT ON COLUMN ont_automation_run.sample_count IS '集合首次采样对象数量，不含对象明细';
CREATE INDEX ont_automation_cooldown ON ont_automation_run(rule_id,admitted_at DESC)
    WHERE admitted_at IS NOT NULL;
CREATE INDEX ont_automation_sample ON ont_automation_run(rule_id,release_no,position_no DESC)
    WHERE sample_count IS NOT NULL;
CREATE INDEX ont_automation_unevaluated ON ont_automation_run(rule_id,release_no,position_no)
    WHERE evaluated_at IS NULL AND kind='OBJECT_SET' AND status IN ('QUEUED','RUNNING','RETRY');
