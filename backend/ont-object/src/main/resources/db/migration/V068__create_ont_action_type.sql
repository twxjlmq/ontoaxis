CREATE TABLE ont_action_type (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    code varchar(64) NOT NULL,
    type_id uuid NOT NULL REFERENCES ont_object_type(id),
    link_type_id uuid REFERENCES ont_link_type(id),
    definition jsonb NOT NULL,
    version bigint NOT NULL CHECK(version>0),
    deleted_at timestamptz,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    CHECK (definition->>'code'=code AND (definition->>'typeId')::uuid=type_id
        AND nullif(definition->>'linkTypeId','')::uuid IS NOT DISTINCT FROM link_type_id)
);
CREATE UNIQUE INDEX ont_action_code ON ont_action_type(issuer,subject,lower(code)) WHERE deleted_at IS NULL;
CREATE INDEX ont_action_target ON ont_action_type(type_id) WHERE deleted_at IS NULL;
CREATE INDEX ont_action_link ON ont_action_type(link_type_id) WHERE deleted_at IS NULL;
COMMENT ON TABLE ont_action_type IS '当前动作类型与适用对象';
COMMENT ON COLUMN ont_action_type.id IS '动作类型内部标识';
COMMENT ON COLUMN ont_action_type.issuer IS '身份签发方';
COMMENT ON COLUMN ont_action_type.subject IS '发起人主体标识';
COMMENT ON COLUMN ont_action_type.code IS '动作 API 名称';
COMMENT ON COLUMN ont_action_type.type_id IS '适用对象类型';
COMMENT ON COLUMN ont_action_type.link_type_id IS '适用关联类型';
COMMENT ON COLUMN ont_action_type.definition IS '动作规则、参数及提交条件';
COMMENT ON COLUMN ont_action_type.version IS '发布版本';
COMMENT ON COLUMN ont_action_type.deleted_at IS '删除时间';
COMMENT ON COLUMN ont_action_type.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_action_type.creator IS '创建人名称';
COMMENT ON COLUMN ont_action_type.create_time IS '创建时间';
COMMENT ON COLUMN ont_action_type.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_action_type.updater IS '更新人名称';
COMMENT ON COLUMN ont_action_type.update_time IS '更新时间';
