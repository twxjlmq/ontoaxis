CREATE TABLE ont_graph_projection (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    head bigint NOT NULL DEFAULT 0,
    generation uuid,
    progress bigint NOT NULL DEFAULT 0,
    building uuid DEFAULT gen_random_uuid(),
    build_progress bigint NOT NULL DEFAULT 0,
    confirmed_at timestamptz,
    attempts integer NOT NULL DEFAULT 0,
    ready_at timestamptz NOT NULL DEFAULT now(),
    lease uuid,
    retired uuid,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    UNIQUE(issuer,subject),
    CHECK (head>=progress AND head>=build_progress)
);
COMMENT ON TABLE ont_graph_projection IS '按负责人隔离的事件序号与独立投影进度';
COMMENT ON COLUMN ont_graph_projection.id IS '内部范围标识，不对图库发送身份域与主体';
COMMENT ON COLUMN ont_graph_projection.issuer IS '签发方';
COMMENT ON COLUMN ont_graph_projection.subject IS '负责人';
COMMENT ON COLUMN ont_graph_projection.head IS '已提交的最后事件号';
COMMENT ON COLUMN ont_graph_projection.generation IS '当前可读图库代号';
COMMENT ON COLUMN ont_graph_projection.progress IS '已确认的在线进度';
COMMENT ON COLUMN ont_graph_projection.building IS '待重建的隔离图库代号';
COMMENT ON COLUMN ont_graph_projection.build_progress IS '独立重建游标';
COMMENT ON COLUMN ont_graph_projection.confirmed_at IS '最近一次确认时间';
COMMENT ON COLUMN ont_graph_projection.attempts IS '连续失败次数';
COMMENT ON COLUMN ont_graph_projection.ready_at IS '最早可领取时间';
COMMENT ON COLUMN ont_graph_projection.lease IS '执行租约令牌';
COMMENT ON COLUMN ont_graph_projection.retired IS '待分批清理的旧投影';
COMMENT ON COLUMN ont_graph_projection.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_graph_projection.creator IS '创建人名称';
COMMENT ON COLUMN ont_graph_projection.create_time IS '创建时间';
COMMENT ON COLUMN ont_graph_projection.updater_id IS '更新人身份标识';
COMMENT ON COLUMN ont_graph_projection.updater IS '更新人名称';
COMMENT ON COLUMN ont_graph_projection.update_time IS '更新时间';
