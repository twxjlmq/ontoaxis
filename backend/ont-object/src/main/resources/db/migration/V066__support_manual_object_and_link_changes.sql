-- 动作与同步共享实例事实，分开记录来源。既有实例、同步运行和事件标识保持不变。
ALTER TABLE ont_object_instance
    ALTER COLUMN run_id DROP NOT NULL,
    ALTER COLUMN baseline_run_id DROP NOT NULL,
    ADD COLUMN deleted_at timestamptz,
    ADD CONSTRAINT ont_instance_origin CHECK ((run_id IS NULL) = (baseline_run_id IS NULL)),
    ADD CONSTRAINT ont_instance_definition FOREIGN KEY (type_id,release_no)
        REFERENCES ont_object_type_release(type_id,release_no);
COMMENT ON COLUMN ont_object_instance.run_id IS '最近一次写入数据的同步运行，人工创建为空';
COMMENT ON COLUMN ont_object_instance.baseline_run_id IS '同步范围基线，人工创建为空';
COMMENT ON COLUMN ont_object_instance.deleted_at IS '删除动作生效时间，空表示未删除，保留业务键以免同步重新创建';

ALTER TABLE ont_object_event
    ALTER COLUMN run_id DROP NOT NULL,
    ADD COLUMN action_request_id uuid,
    DROP CONSTRAINT ont_object_event_kind_check,
    ADD CONSTRAINT ont_object_event_kind_check CHECK (kind IN ('CREATE','UPDATE','MISSING','RESTORE','DELETE')),
    ADD CONSTRAINT ont_event_origin CHECK ((run_id IS NULL) <> (action_request_id IS NULL));
COMMENT ON COLUMN ont_object_event.run_id IS '产生本次事件的同步运行，动作事件为空';
COMMENT ON COLUMN ont_object_event.action_request_id IS '产生本次事件的动作请求标识，同步事件为空';
COMMENT ON COLUMN ont_object_event.kind IS '创建、修改、来源缺失、恢复或人工删除';

ALTER TABLE ont_link_instance
    ALTER COLUMN run_id DROP NOT NULL,
    ADD COLUMN create_action_id uuid,
    ADD COLUMN end_action_id uuid,
    ADD CONSTRAINT ont_link_origin CHECK ((run_id IS NULL) <> (create_action_id IS NULL)),
    ADD CONSTRAINT ont_link_definition FOREIGN KEY (type_id,release_no)
        REFERENCES ont_link_type_release(type_id,release_no);
COMMENT ON COLUMN ont_link_instance.run_id IS '建立关系的同步运行，人工创建为空';
COMMENT ON COLUMN ont_link_instance.create_action_id IS '建立关系的动作请求标识，同步建立为空';
COMMENT ON COLUMN ont_link_instance.end_action_id IS '解除关系的动作请求标识，非动作解除为空';
CREATE INDEX ont_link_manual_ended ON ont_link_instance(type_id,source_id,target_id)
    WHERE end_action_id IS NOT NULL;
