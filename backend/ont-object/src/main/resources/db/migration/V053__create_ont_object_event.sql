CREATE TABLE ont_object_event (
    id uuid PRIMARY KEY,
    instance_id uuid NOT NULL REFERENCES ont_object_instance(id),
    run_id uuid NOT NULL REFERENCES ont_object_sync_run(id),
    version bigint NOT NULL,
    kind varchar(16) NOT NULL CHECK (kind IN ('CREATE','UPDATE','MISSING','RESTORE')),
    properties jsonb NOT NULL,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    UNIQUE (instance_id,version)
);
CREATE INDEX ont_object_event_run ON ont_object_event(run_id);
COMMENT ON TABLE ont_object_event IS '对象实例每次变更的不可变快照';
COMMENT ON COLUMN ont_object_event.id IS '事件唯一标识';
COMMENT ON COLUMN ont_object_event.instance_id IS '实例标识';
COMMENT ON COLUMN ont_object_event.run_id IS '来源同步';
COMMENT ON COLUMN ont_object_event.version IS '变更后版本';
COMMENT ON COLUMN ont_object_event.kind IS '事件类型';
COMMENT ON COLUMN ont_object_event.properties IS '变更后属性快照';
COMMENT ON COLUMN ont_object_event.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_object_event.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_event.create_time IS '创建时间';
