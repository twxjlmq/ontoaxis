CREATE TABLE sys_operation_audit (
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    id varchar(50) PRIMARY KEY,
    resource_type varchar(64) NOT NULL,
    resource_id varchar(255) NOT NULL,
    operation varchar(64) NOT NULL,
    actor_issuer varchar(512) NOT NULL,
    actor_subject varchar(255) NOT NULL,
    target_issuer varchar(512),
    target_subject varchar(255),
    summary varchar(512) NOT NULL,
    resource_version bigint,
    previous_state jsonb,
    resulting_state jsonb,
    occurred_at timestamp with time zone NOT NULL,
    CHECK ((target_issuer IS NULL) = (target_subject IS NULL)),
    CHECK (previous_state IS NULL OR jsonb_typeof(previous_state) = 'object'),
    CHECK (resulting_state IS NULL OR jsonb_typeof(resulting_state) = 'object')
);

CREATE INDEX sys_operation_audit_resource_idx ON sys_operation_audit(resource_type, resource_id, occurred_at);

CREATE INDEX sys_operation_audit_actor_idx ON sys_operation_audit(actor_issuer, actor_subject, occurred_at);

COMMENT ON TABLE sys_operation_audit IS '统一普通管理操作成功审计，与业务变更同事务，保留资源及操作者快照';

COMMENT ON COLUMN sys_operation_audit.id IS '统一管理操作审计事件唯一标识';

COMMENT ON COLUMN sys_operation_audit.resource_type IS '业务资源类型稳定编码，如ROLE或MENU，允许后续扩展';

COMMENT ON COLUMN sys_operation_audit.resource_id IS '资源稳定标识快照，不关联业务外键以保留删除历史';

COMMENT ON COLUMN sys_operation_audit.operation IS '管理操作的稳定编码';

COMMENT ON COLUMN sys_operation_audit.actor_issuer IS '操作者经过验证的身份签发者';

COMMENT ON COLUMN sys_operation_audit.actor_subject IS '操作者在身份源中的稳定主体标识';

COMMENT ON COLUMN sys_operation_audit.target_issuer IS '目标身份签发者，非成员操作为空并与目标主体同时为空';

COMMENT ON COLUMN sys_operation_audit.target_subject IS '目标稳定主体，非成员操作为空并与目标签发者同时为空';

COMMENT ON COLUMN sys_operation_audit.summary IS '经过筛选的操作摘要，不包含凭据或完整请求';

COMMENT ON COLUMN sys_operation_audit.resource_version IS '操作后的资源版本，删除时记录删除前版本，未提供时为空';

COMMENT ON COLUMN sys_operation_audit.previous_state IS '变更前白名单快照，未采集时为空，根对象且UTF8序列化最多131072字节';

COMMENT ON COLUMN sys_operation_audit.resulting_state IS '变更后白名单快照，删除时为空，根对象且UTF8序列化最多131072字节';

COMMENT ON COLUMN sys_operation_audit.occurred_at IS '操作发生时间点，与业务变更在同一事务提交';

COMMENT ON COLUMN sys_operation_audit.create_time IS '创建时间';

COMMENT ON COLUMN sys_operation_audit.creator IS '创建人';

COMMENT ON COLUMN sys_operation_audit.creator_id IS '创建人ID';

COMMENT ON COLUMN sys_operation_audit.updater IS '更新人';

COMMENT ON COLUMN sys_operation_audit.updater_id IS '更新人ID';

COMMENT ON COLUMN sys_operation_audit.update_time IS '更新时间';
