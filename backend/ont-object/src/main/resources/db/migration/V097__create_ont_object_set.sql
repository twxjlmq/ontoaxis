CREATE TABLE ont_object_set (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    type_id uuid NOT NULL REFERENCES ont_object_type(id),
    version bigint NOT NULL DEFAULT 1 CHECK (version > 0),
    deleted_at timestamptz,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_object_set_owner ON ont_object_set(type_id,issuer,subject,update_time DESC,id) WHERE deleted_at IS NULL;
COMMENT ON TABLE ont_object_set IS '对象浏览器保存的个人对象集合';
COMMENT ON COLUMN ont_object_set.id IS '集合标识';
COMMENT ON COLUMN ont_object_set.issuer IS '身份签发方';
COMMENT ON COLUMN ont_object_set.subject IS '负责人主体';
COMMENT ON COLUMN ont_object_set.type_id IS '固定对象类型';
COMMENT ON COLUMN ont_object_set.version IS '当前版本';
COMMENT ON COLUMN ont_object_set.deleted_at IS '移除时间，移除后所有历史版本不可访问';
COMMENT ON COLUMN ont_object_set.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_object_set.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_set.create_time IS '创建时间';
COMMENT ON COLUMN ont_object_set.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_object_set.updater IS '更新人名称';
COMMENT ON COLUMN ont_object_set.update_time IS '更新时间';
