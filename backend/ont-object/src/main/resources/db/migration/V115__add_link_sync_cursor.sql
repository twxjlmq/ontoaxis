ALTER TABLE ont_link_sync_run
    ADD COLUMN retry_of uuid,
    ADD CONSTRAINT ont_link_sync_retry_origin FOREIGN KEY (type_id,retry_of,release_no)
        REFERENCES ont_link_sync_run(type_id,id,release_no),
    ADD CONSTRAINT ont_link_sync_retry_distinct CHECK (retry_of <> id),
    ADD COLUMN cursor_field varchar(255) NOT NULL DEFAULT '',
    ADD COLUMN cursor_lower_bound varchar(64) NOT NULL DEFAULT '',
    ADD COLUMN cursor_value varchar(64) NOT NULL DEFAULT '',
    ADD CONSTRAINT ont_link_sync_cursor_state CHECK (
        (cursor_field <> '' OR (cursor_lower_bound = '' AND cursor_value = ''))
        AND (cursor_lower_bound = '' OR cursor_lower_bound ~ '^-?[0-9]+$')
        AND (cursor_value = '' OR (status = 'SUCCEEDED' AND NOT preview AND cursor_value ~ '^-?[0-9]+$'))
    );
CREATE INDEX ont_link_sync_last_commit ON ont_link_sync_run(type_id, release_no, finished_at DESC, id)
    WHERE status = 'SUCCEEDED' AND NOT preview;
COMMENT ON COLUMN ont_link_sync_run.cursor_field IS '数据集递增列名，空串表示全量同步';
COMMENT ON COLUMN ont_link_sync_run.retry_of IS '重试所关联的同类型同版本失败运行，首次运行为空';
COMMENT ON COLUMN ont_link_sync_run.cursor_lower_bound IS '本次读取采用的游标下界，空串表示从头读取';
COMMENT ON COLUMN ont_link_sync_run.cursor_value IS '本次成功提交的游标，预览、失败和全量同步均为空串';
