-- 历史记录无法确定调用关系时保留空值。观测数据可独立清理，不设跨模块外键。
ALTER TABLE ont_object_event
    ADD COLUMN source_trace_id uuid,
    ADD COLUMN source_span_id uuid,
    ADD CONSTRAINT ont_object_event_source_pair CHECK ((source_trace_id IS NULL) = (source_span_id IS NULL));

COMMENT ON COLUMN ont_object_event.source_trace_id IS '对象变更发生时的执行链路标识';
COMMENT ON COLUMN ont_object_event.source_span_id IS '对象变更发生时的执行段标识';
