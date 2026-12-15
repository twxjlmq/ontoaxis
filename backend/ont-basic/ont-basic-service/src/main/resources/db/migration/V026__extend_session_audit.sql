-- 仅认证失败可没有已验证的主体，管理变更始终要求完整的操作人。
ALTER TABLE sys_change_audit_log
    ALTER COLUMN actor_issuer DROP NOT NULL,
    ALTER COLUMN actor_subject DROP NOT NULL,
    ADD CONSTRAINT sys_audit_verified_actor CHECK (
        (actor_issuer IS NOT NULL AND actor_subject IS NOT NULL)
        OR (actor_issuer IS NULL AND actor_subject IS NULL AND resource_type = 'SESSION' AND operation = 'LOGIN_FAILURE')
    );
COMMENT ON COLUMN sys_change_audit_log.actor_issuer IS '已验证身份的签发者，匿名登录失败为空';
COMMENT ON COLUMN sys_change_audit_log.actor_subject IS '已验证主体标识，匿名登录失败为空';
CREATE INDEX sys_audit_time_idx ON sys_change_audit_log(occurred_at DESC, id DESC);
CREATE INDEX sys_audit_type_time_idx ON sys_change_audit_log(resource_type, occurred_at DESC, id DESC);
