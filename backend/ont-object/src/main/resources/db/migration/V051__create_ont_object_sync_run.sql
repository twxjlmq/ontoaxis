CREATE TABLE ont_object_sync_run (
    id uuid PRIMARY KEY,
    read_id uuid NOT NULL UNIQUE,
    type_id uuid NOT NULL,
    release_no bigint NOT NULL,
    dataset_id uuid NOT NULL,
    revision bigint NOT NULL,
    preview boolean NOT NULL,
    retry_of uuid REFERENCES ont_object_sync_run(id),
    status varchar(16) NOT NULL CHECK (status IN ('RUNNING','FAILED','CANCELLED','SUCCEEDED')),
    started_at timestamptz NOT NULL DEFAULT now(),
    finished_at timestamptz,
    created integer NOT NULL DEFAULT 0,
    updated integer NOT NULL DEFAULT 0,
    unchanged integer NOT NULL DEFAULT 0,
    missing integer NOT NULL DEFAULT 0,
    issues jsonb NOT NULL DEFAULT '[]',
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (type_id,release_no) REFERENCES ont_object_type_release(type_id,release_no),
    UNIQUE (type_id,id,release_no)
);
CREATE UNIQUE INDEX ont_object_sync_active ON ont_object_sync_run(type_id) WHERE status='RUNNING';
CREATE INDEX ont_object_sync_history ON ont_object_sync_run(type_id,started_at DESC,id);
COMMENT ON TABLE ont_object_sync_run IS '按对象类型固定发布版本的一次全量同步或差异预览';
COMMENT ON COLUMN ont_object_sync_run.id IS '调用方同步幂等请求号';
COMMENT ON COLUMN ont_object_sync_run.read_id IS '分配给数据集读取的独立请求号';
COMMENT ON COLUMN ont_object_sync_run.type_id IS '对象类型';
COMMENT ON COLUMN ont_object_sync_run.release_no IS '固定类型和映射版本';
COMMENT ON COLUMN ont_object_sync_run.dataset_id IS '逻辑数据集';
COMMENT ON COLUMN ont_object_sync_run.revision IS '数据集版本';
COMMENT ON COLUMN ont_object_sync_run.preview IS '为真时只计算差异';
COMMENT ON COLUMN ont_object_sync_run.retry_of IS '上次失败或取消运行';
COMMENT ON COLUMN ont_object_sync_run.status IS '运行状态';
COMMENT ON COLUMN ont_object_sync_run.started_at IS '启动时间';
COMMENT ON COLUMN ont_object_sync_run.finished_at IS '完成时间';
COMMENT ON COLUMN ont_object_sync_run.created IS '新增数';
COMMENT ON COLUMN ont_object_sync_run.updated IS '变化与恢复数';
COMMENT ON COLUMN ont_object_sync_run.unchanged IS '保持不变数';
COMMENT ON COLUMN ont_object_sync_run.missing IS '新标记待删除数';
COMMENT ON COLUMN ont_object_sync_run.issues IS '质量问题与失败摘要';
COMMENT ON COLUMN ont_object_sync_run.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_object_sync_run.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_sync_run.create_time IS '创建时间';
COMMENT ON COLUMN ont_object_sync_run.updater_id IS '最近修改人身份标识';
COMMENT ON COLUMN ont_object_sync_run.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_object_sync_run.update_time IS '最近修改时间';
