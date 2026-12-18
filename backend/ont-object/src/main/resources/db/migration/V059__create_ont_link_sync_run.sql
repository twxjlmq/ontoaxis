CREATE TABLE ont_link_sync_run (
    id uuid PRIMARY KEY,
    type_id uuid NOT NULL,
    release_no bigint NOT NULL,
    read_id uuid NOT NULL UNIQUE,
    preview boolean NOT NULL,
    status varchar(12) NOT NULL CHECK(status IN ('RUNNING','SUCCEEDED','FAILED')),
    matched integer NOT NULL DEFAULT 0,
    created integer NOT NULL DEFAULT 0,
    ended integer NOT NULL DEFAULT 0,
    issues jsonb NOT NULL DEFAULT '[]',
    finished_at timestamptz,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY(type_id,release_no) REFERENCES ont_link_type_release(type_id,release_no),
    UNIQUE(type_id,id,release_no)
);
CREATE UNIQUE INDEX ont_link_running ON ont_link_sync_run(type_id) WHERE status='RUNNING';
CREATE INDEX ont_link_history ON ont_link_sync_run(type_id,create_time DESC,id);
COMMENT ON TABLE ont_link_sync_run IS '关联同步与差异预览运行';
COMMENT ON COLUMN ont_link_sync_run.id IS '运行标识';
COMMENT ON COLUMN ont_link_sync_run.type_id IS '关联类型';
COMMENT ON COLUMN ont_link_sync_run.release_no IS '固定的映射版本';
COMMENT ON COLUMN ont_link_sync_run.read_id IS '独立数据集读取标识';
COMMENT ON COLUMN ont_link_sync_run.preview IS '仅预览差异';
COMMENT ON COLUMN ont_link_sync_run.status IS '运行状态';
COMMENT ON COLUMN ont_link_sync_run.matched IS '有效匹配数量';
COMMENT ON COLUMN ont_link_sync_run.created IS '新建边数量';
COMMENT ON COLUMN ont_link_sync_run.ended IS '关闭边数量';
COMMENT ON COLUMN ont_link_sync_run.issues IS '质量诊断';
COMMENT ON COLUMN ont_link_sync_run.finished_at IS '完成时间';
COMMENT ON COLUMN ont_link_sync_run.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_link_sync_run.creator IS '创建人名称';
COMMENT ON COLUMN ont_link_sync_run.create_time IS '创建时间';
COMMENT ON COLUMN ont_link_sync_run.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_link_sync_run.updater IS '更新人名称';
COMMENT ON COLUMN ont_link_sync_run.update_time IS '更新时间';
