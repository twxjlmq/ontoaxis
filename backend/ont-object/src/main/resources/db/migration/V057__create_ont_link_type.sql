CREATE TABLE ont_link_type (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    code varchar(64) NOT NULL,
    source_type_id uuid NOT NULL REFERENCES ont_object_type(id),
    target_type_id uuid NOT NULL REFERENCES ont_object_type(id),
    definition jsonb NOT NULL,
    version bigint NOT NULL CHECK(version>0),
    deleted_at timestamptz,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    CHECK (definition->>'code'=code AND (definition->>'sourceTypeId')::uuid=source_type_id
        AND (definition->>'targetTypeId')::uuid=target_type_id)
);
CREATE UNIQUE INDEX ont_link_code ON ont_link_type(issuer,subject,lower(code)) WHERE deleted_at IS NULL;
CREATE INDEX ont_link_source_type ON ont_link_type(source_type_id) WHERE deleted_at IS NULL;
CREATE INDEX ont_link_target_type ON ont_link_type(target_type_id) WHERE deleted_at IS NULL;
COMMENT ON TABLE ont_link_type IS '当前关联类型与映射';
COMMENT ON COLUMN ont_link_type.id IS '关联类型内部标识';
COMMENT ON COLUMN ont_link_type.issuer IS '负责人身份域';
COMMENT ON COLUMN ont_link_type.subject IS '负责人主体标识';
COMMENT ON COLUMN ont_link_type.code IS '关联 API 名称';
COMMENT ON COLUMN ont_link_type.source_type_id IS '来源对象类型';
COMMENT ON COLUMN ont_link_type.target_type_id IS '目标对象类型';
COMMENT ON COLUMN ont_link_type.definition IS '正反名称与关联映射';
COMMENT ON COLUMN ont_link_type.version IS '当前发布版本';
COMMENT ON COLUMN ont_link_type.deleted_at IS '移除时间';
COMMENT ON COLUMN ont_link_type.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_link_type.creator IS '创建人名称';
COMMENT ON COLUMN ont_link_type.create_time IS '创建时间';
COMMENT ON COLUMN ont_link_type.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_link_type.updater IS '更新人名称';
COMMENT ON COLUMN ont_link_type.update_time IS '更新时间';
