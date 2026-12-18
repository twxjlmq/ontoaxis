CREATE TABLE sys_change_audit_log (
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
    actor_issuer varchar(512),
    actor_subject varchar(255),
    target_issuer varchar(512),
    target_subject varchar(255),
    summary varchar(512) NOT NULL,
    resource_version bigint,
    previous_state jsonb,
    resulting_state jsonb,
    occurred_at timestamp with time zone NOT NULL,
    CONSTRAINT sys_audit_verified_actor CHECK (
        (actor_issuer IS NOT NULL AND actor_subject IS NOT NULL)
        OR (actor_issuer IS NULL AND actor_subject IS NULL AND resource_type = 'SESSION' AND operation = 'LOGIN_FAILURE')
    ),
    CHECK ((target_issuer IS NULL) = (target_subject IS NULL)),
    CHECK (previous_state IS NULL OR jsonb_typeof(previous_state) = 'object'),
    CHECK (resulting_state IS NULL OR jsonb_typeof(resulting_state) = 'object')
);

CREATE INDEX sys_change_audit_log_resource_idx ON sys_change_audit_log(resource_type, resource_id, occurred_at);

CREATE INDEX sys_change_audit_log_actor_idx ON sys_change_audit_log(actor_issuer, actor_subject, occurred_at);

CREATE INDEX sys_audit_time_idx ON sys_change_audit_log(occurred_at DESC, id DESC);
CREATE INDEX sys_audit_type_time_idx ON sys_change_audit_log(resource_type, occurred_at DESC, id DESC);

COMMENT ON TABLE sys_change_audit_log IS '系统资源变更审计日志，涵盖角色、菜单、操作类型及数据范围等变更';
COMMENT ON COLUMN sys_change_audit_log.id IS '统一管理操作审计事件唯一标识';
COMMENT ON COLUMN sys_change_audit_log.resource_type IS '业务资源类型稳定编码，如ROLE或MENU，允许后续扩展';
COMMENT ON COLUMN sys_change_audit_log.resource_id IS '资源稳定标识快照，不关联业务外键以保留删除历史';
COMMENT ON COLUMN sys_change_audit_log.operation IS '管理操作的稳定编码';
COMMENT ON COLUMN sys_change_audit_log.actor_issuer IS '已验证身份的签发者，匿名登录失败为空';
COMMENT ON COLUMN sys_change_audit_log.actor_subject IS '已验证主体标识，匿名登录失败为空';
COMMENT ON COLUMN sys_change_audit_log.target_issuer IS '目标身份签发者，非成员操作为空并与目标主体同时为空';
COMMENT ON COLUMN sys_change_audit_log.target_subject IS '目标稳定主体，非成员操作为空并与目标签发者同时为空';
COMMENT ON COLUMN sys_change_audit_log.summary IS '经过筛选的操作摘要，不包含凭据或完整请求';
COMMENT ON COLUMN sys_change_audit_log.resource_version IS '操作后的资源版本，删除时记录删除前版本，未提供时为空';
COMMENT ON COLUMN sys_change_audit_log.previous_state IS '变更前白名单快照，未采集时为空，根对象且UTF8序列化最多131072字节';
COMMENT ON COLUMN sys_change_audit_log.resulting_state IS '变更后白名单快照，删除时为空，根对象且UTF8序列化最多131072字节';
COMMENT ON COLUMN sys_change_audit_log.occurred_at IS '操作发生时间点';
COMMENT ON COLUMN sys_change_audit_log.create_time IS '创建时间';
COMMENT ON COLUMN sys_change_audit_log.creator IS '创建人';
COMMENT ON COLUMN sys_change_audit_log.creator_id IS '创建人ID';
COMMENT ON COLUMN sys_change_audit_log.updater IS '更新人';
COMMENT ON COLUMN sys_change_audit_log.updater_id IS '更新人ID';
COMMENT ON COLUMN sys_change_audit_log.update_time IS '更新时间';
