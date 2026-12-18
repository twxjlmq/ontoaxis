CREATE TABLE ont_action_run (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    action_id uuid NOT NULL REFERENCES ont_action_type(id),
    type_id uuid NOT NULL REFERENCES ont_object_type(id),
    type_version bigint NOT NULL,
    link_release bigint,
    target_version bigint,
    release_no bigint NOT NULL,
    name varchar(100) NOT NULL,
    request jsonb NOT NULL,
    object_id uuid,
    status varchar(16) NOT NULL CHECK(status IN ('PENDING','SUCCEEDED','FAILED','REJECTED')),
    message text NOT NULL,
    result jsonb,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    CHECK ((status='SUCCEEDED')=(result IS NOT NULL))
);
CREATE INDEX ont_action_runs ON ont_action_run(issuer,subject,create_time DESC,id);
CREATE INDEX ont_action_history ON ont_action_run(action_id,create_time DESC,id);
CREATE INDEX ont_action_object_history ON ont_action_run(object_id,create_time DESC,id);
COMMENT ON TABLE ont_action_run IS '动作请求、审批衔接和执行结论';
COMMENT ON COLUMN ont_action_run.type_id IS '发起时适用的对象类型';
COMMENT ON COLUMN ont_action_run.type_version IS '发起时对象类型版本';
COMMENT ON COLUMN ont_action_run.link_release IS '发起时关联类型版本';
COMMENT ON COLUMN ont_action_run.target_version IS '发起时目标端点模型版本';
COMMENT ON COLUMN ont_action_run.id IS '动作请求及幂等标识';
COMMENT ON COLUMN ont_action_run.issuer IS '身份签发方';
COMMENT ON COLUMN ont_action_run.subject IS '发起人主体标识';
COMMENT ON COLUMN ont_action_run.action_id IS '动作类型';
COMMENT ON COLUMN ont_action_run.release_no IS '请求指定的动作版本';
COMMENT ON COLUMN ont_action_run.name IS '动作名称';
COMMENT ON COLUMN ont_action_run.request IS '不可变的请求参数与预期版本';
COMMENT ON COLUMN ont_action_run.object_id IS '作用对象标识';
COMMENT ON COLUMN ont_action_run.status IS '对象侧执行状态';
COMMENT ON COLUMN ont_action_run.message IS '安全的执行结论';
COMMENT ON COLUMN ont_action_run.result IS '变更结果';
COMMENT ON COLUMN ont_action_run.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_action_run.creator IS '创建人名称';
COMMENT ON COLUMN ont_action_run.create_time IS '创建时间';
COMMENT ON COLUMN ont_action_run.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_action_run.updater IS '更新人名称';
COMMENT ON COLUMN ont_action_run.update_time IS '更新时间';
