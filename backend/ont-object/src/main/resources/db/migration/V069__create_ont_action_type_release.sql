CREATE TABLE ont_action_type_release (
    action_id uuid NOT NULL REFERENCES ont_action_type(id),
    release_no bigint NOT NULL,
    definition jsonb NOT NULL,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY(action_id,release_no)
);

COMMENT ON TABLE ont_action_type_release IS '不可变动作类型版本';
COMMENT ON COLUMN ont_action_type_release.action_id IS '动作类型标识';
COMMENT ON COLUMN ont_action_type_release.release_no IS '动作发布版本';
COMMENT ON COLUMN ont_action_type_release.definition IS '动作规则、参数及提交条件';
COMMENT ON COLUMN ont_action_type_release.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_action_type_release.creator IS '创建人名称';
COMMENT ON COLUMN ont_action_type_release.create_time IS '创建时间';
