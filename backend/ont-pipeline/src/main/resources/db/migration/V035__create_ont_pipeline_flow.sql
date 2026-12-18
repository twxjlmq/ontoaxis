CREATE TABLE ont_pipeline_flow (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    name varchar(80) NOT NULL,
    description varchar(500) NOT NULL,
    nodes jsonb NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    published_version bigint NOT NULL DEFAULT 0,
    deleted boolean NOT NULL DEFAULT false,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_pipeline_owner ON ont_pipeline_flow(issuer,subject,update_time DESC,id) WHERE NOT deleted;
COMMENT ON TABLE ont_pipeline_flow IS 'Pipeline Builder 保存的规则图与部署指针';
COMMENT ON COLUMN ont_pipeline_flow.id IS '数据管道标识';
COMMENT ON COLUMN ont_pipeline_flow.issuer IS '身份签发方';
COMMENT ON COLUMN ont_pipeline_flow.subject IS '负责人主体';
COMMENT ON COLUMN ont_pipeline_flow.name IS '管道名称';
COMMENT ON COLUMN ont_pipeline_flow.description IS '用途说明';
COMMENT ON COLUMN ont_pipeline_flow.nodes IS '有序规则和画布布局';
COMMENT ON COLUMN ont_pipeline_flow.version IS '并发修改版本';
COMMENT ON COLUMN ont_pipeline_flow.published_version IS '最近发布版本，零表示未发布';
COMMENT ON COLUMN ont_pipeline_flow.deleted IS '管道已删除，历史部署仅供固定版本引用';
COMMENT ON COLUMN ont_pipeline_flow.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_pipeline_flow.creator IS '创建人名称';
COMMENT ON COLUMN ont_pipeline_flow.create_time IS '创建时间';
COMMENT ON COLUMN ont_pipeline_flow.updater_id IS '最近修改人身份标识';
COMMENT ON COLUMN ont_pipeline_flow.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_pipeline_flow.update_time IS '最近修改时间';
