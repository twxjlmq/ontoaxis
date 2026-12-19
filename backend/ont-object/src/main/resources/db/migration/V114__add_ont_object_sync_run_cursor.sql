ALTER TABLE ont_object_sync_run
    ADD COLUMN cursor_field varchar(255) NOT NULL DEFAULT '',
    ADD COLUMN cursor_value varchar(64) NOT NULL DEFAULT '',
    ADD CONSTRAINT ont_object_sync_cursor_commit CHECK (
        cursor_value='' OR (status='SUCCEEDED' AND NOT preview AND cursor_field<>'' AND cursor_value ~ '^-?[0-9]+$')
    );
CREATE INDEX ont_object_sync_checkpoint ON ont_object_sync_run(type_id,finished_at DESC,id)
    WHERE status='SUCCEEDED' AND NOT preview;

COMMENT ON TABLE ont_object_sync_run IS '固定对象类型和数据集版本的全量、增量同步或差异预览';
COMMENT ON COLUMN ont_object_sync_run.cursor_field IS '增量同步的单调递增整数列，空串表示全量';
COMMENT ON COLUMN ont_object_sync_run.cursor_value IS '正式成功提交的增量边界，无进度时为空串';
