CREATE TABLE ont_pipeline_release (
    flow_id uuid NOT NULL REFERENCES ont_pipeline_flow(id),
    release_no bigint NOT NULL CHECK (release_no > 0),
    name varchar(80) NOT NULL,
    description varchar(500) NOT NULL,
    nodes jsonb NOT NULL,
    inputs jsonb NOT NULL,
    published_at timestamptz NOT NULL DEFAULT now(),
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz GENERATED ALWAYS AS (published_at) STORED,
    PRIMARY KEY(flow_id,release_no)
);

COMMENT ON TABLE ont_pipeline_release IS '不可变的清洗规则版本';
COMMENT ON COLUMN ont_pipeline_release.flow_id IS '管道标识';
COMMENT ON COLUMN ont_pipeline_release.release_no IS '发布版本号';
COMMENT ON COLUMN ont_pipeline_release.name IS '发布名称';
COMMENT ON COLUMN ont_pipeline_release.description IS '发布用途';
COMMENT ON COLUMN ont_pipeline_release.nodes IS '发布时的清洗图';
COMMENT ON COLUMN ont_pipeline_release.inputs IS '来源、来源版本与结构指纹';
COMMENT ON COLUMN ont_pipeline_release.published_at IS '发布时间';
COMMENT ON COLUMN ont_pipeline_release.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_pipeline_release.creator IS '创建人名称';
COMMENT ON COLUMN ont_pipeline_release.create_time IS '创建时间';
