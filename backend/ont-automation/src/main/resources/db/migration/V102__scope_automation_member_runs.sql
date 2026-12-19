-- 旧事件以提交版本去重，逐对象模式在不同计划点可再次处理同一对象版本。
CREATE UNIQUE INDEX ont_automation_event_unique ON ont_automation_run(rule_id,event_id,event_version)
    WHERE kind NOT IN ('SET_EACH','SET_ENTER','SET_EXIT');
CREATE UNIQUE INDEX ont_automation_member_unique ON ont_automation_run(rule_id,release_no,position_no,event_id)
    WHERE kind IN ('SET_EACH','SET_ENTER','SET_EXIT');
ALTER TABLE ont_automation_run DROP CONSTRAINT ont_automation_run_rule_id_event_id_event_version_key;
CREATE INDEX ont_automation_member_cooldown ON ont_automation_run(rule_id,event_id,admitted_at DESC)
    WHERE admitted_at IS NOT NULL;
