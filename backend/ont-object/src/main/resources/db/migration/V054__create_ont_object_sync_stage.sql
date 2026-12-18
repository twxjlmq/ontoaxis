CREATE TABLE ont_object_sync_stage (
    run_id uuid NOT NULL REFERENCES ont_object_sync_run(id),
    business_key varchar(512) NOT NULL,
    properties jsonb NOT NULL,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (run_id,business_key)
);
COMMENT ON TABLE ont_object_sync_stage IS '按运行隔离的临时行，结束后清除';
COMMENT ON COLUMN ont_object_sync_stage.run_id IS '所属运行';
COMMENT ON COLUMN ont_object_sync_stage.business_key IS '规范化主键，跨批次唯一';
COMMENT ON COLUMN ont_object_sync_stage.properties IS '映射后的待校验属性';
COMMENT ON COLUMN ont_object_sync_stage.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_object_sync_stage.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_sync_stage.create_time IS '创建时间';
