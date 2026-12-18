CREATE TABLE ont_object_type (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    owner_name varchar(100) NOT NULL,
    code varchar(64) NOT NULL,
    definition jsonb NOT NULL,
    version bigint NOT NULL DEFAULT 1 CHECK (version > 0),
    deleted_at timestamptz,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    CHECK (definition ->> 'code' = code)
);
CREATE UNIQUE INDEX ont_object_type_code ON ont_object_type(issuer, subject, lower(code)) WHERE deleted_at IS NULL;
CREATE INDEX ont_object_type_owner ON ont_object_type(issuer, subject, update_time DESC, id) WHERE deleted_at IS NULL;
COMMENT ON TABLE ont_object_type IS '对象类型目录和当前生效定义';
COMMENT ON COLUMN ont_object_type.id IS '类型内部标识，与实例主键无关';
COMMENT ON COLUMN ont_object_type.issuer IS '负责人身份签发方';
COMMENT ON COLUMN ont_object_type.subject IS '负责人在签发方的稳定身份';
COMMENT ON COLUMN ont_object_type.owner_name IS '负责人显示名';
COMMENT ON COLUMN ont_object_type.code IS '负责人范围内不区分大小写的类型 API 名称';
COMMENT ON COLUMN ont_object_type.definition IS '当前类型、属性及映射配置，不含实例行';
COMMENT ON COLUMN ont_object_type.version IS '并发修改及生效版本，从一递增';
COMMENT ON COLUMN ont_object_type.deleted_at IS '删除时间，空值表示仍可用';
COMMENT ON COLUMN ont_object_type.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_object_type.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_type.create_time IS '创建时间';
COMMENT ON COLUMN ont_object_type.updater_id IS '最近修改人身份标识';
COMMENT ON COLUMN ont_object_type.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_object_type.update_time IS '最近修改时间';
