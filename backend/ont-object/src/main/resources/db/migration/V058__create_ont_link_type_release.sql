CREATE TABLE ont_link_type_release (
    type_id uuid NOT NULL REFERENCES ont_link_type(id),
    release_no bigint NOT NULL,
    definition jsonb NOT NULL,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY(type_id,release_no)
);

COMMENT ON TABLE ont_link_type_release IS '关联类型的不可变定义快照';
COMMENT ON COLUMN ont_link_type_release.type_id IS '关联类型';
COMMENT ON COLUMN ont_link_type_release.release_no IS '发布版本';
COMMENT ON COLUMN ont_link_type_release.definition IS '端点、映射和属性配置';
COMMENT ON COLUMN ont_link_type_release.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_link_type_release.creator IS '创建人名称';
COMMENT ON COLUMN ont_link_type_release.create_time IS '创建时间';
