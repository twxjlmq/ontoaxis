-- 历史记录无法确定调用关系时保留空值。观测数据可独立清理，不设跨模块外键。
ALTER TABLE ont_automation_run
    ADD COLUMN source_trace_id uuid,
    ADD COLUMN source_span_id uuid,
    ADD CONSTRAINT ont_automation_run_source_pair CHECK ((source_trace_id IS NULL) = (source_span_id IS NULL));

COMMENT ON COLUMN ont_automation_run.source_trace_id IS '触发事件的执行链路标识';
COMMENT ON COLUMN ont_automation_run.source_span_id IS '触发事件的执行段标识';
