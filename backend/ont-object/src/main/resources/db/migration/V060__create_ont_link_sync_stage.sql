CREATE TABLE ont_link_sync_stage (
    run_id uuid NOT NULL REFERENCES ont_link_sync_run(id),
    ordinal integer NOT NULL,
    source_key text,
    target_key text,
    properties jsonb NOT NULL,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY(run_id,ordinal)
);

COMMENT ON TABLE ont_link_sync_stage IS '按运行隔离的临时关联映射，提交或失败后清理';
COMMENT ON COLUMN ont_link_sync_stage.run_id IS '同步运行';
COMMENT ON COLUMN ont_link_sync_stage.ordinal IS '批次内累积行号';
COMMENT ON COLUMN ont_link_sync_stage.source_key IS '规范化来源业务键';
COMMENT ON COLUMN ont_link_sync_stage.target_key IS '规范化目标业务键';
COMMENT ON COLUMN ont_link_sync_stage.properties IS '映射属性值';
COMMENT ON COLUMN ont_link_sync_stage.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_link_sync_stage.creator IS '创建人名称';
COMMENT ON COLUMN ont_link_sync_stage.create_time IS '创建时间';
