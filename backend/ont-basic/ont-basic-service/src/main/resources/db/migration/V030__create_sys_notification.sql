ALTER TABLE sys_identity
    ADD COLUMN role_notifications boolean NOT NULL DEFAULT true,
    ADD COLUMN token_notifications boolean NOT NULL DEFAULT true;
COMMENT ON COLUMN sys_identity.role_notifications IS '接收本人角色变动提醒';
COMMENT ON COLUMN sys_identity.token_notifications IS '接收本人个人令牌变动提醒';

CREATE TABLE sys_notification (
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    kind varchar(32) NOT NULL CHECK (kind IN ('ROLE_ASSIGNED','ROLE_REVOKED','TOKEN_CREATED','TOKEN_ROTATED','TOKEN_REVOKED')),
    source_id varchar(50) NOT NULL,
    granted_at timestamptz,
    delivery_status varchar(16) NOT NULL CHECK (delivery_status IN ('DELIVERED','MUTED','FAILED')),
    attempts integer NOT NULL CHECK (attempts > 0),
    sent_at timestamptz NOT NULL DEFAULT current_timestamp,
    read_at timestamptz,
    CHECK ((kind IN ('ROLE_ASSIGNED','ROLE_REVOKED')) = (granted_at IS NOT NULL)),
    UNIQUE NULLS NOT DISTINCT (issuer, subject, kind, source_id, granted_at)
);
CREATE INDEX idx_sys_notification_inbox ON sys_notification (issuer, subject, sent_at DESC, id DESC)
    WHERE delivery_status = 'DELIVERED';
CREATE INDEX idx_sys_notification_unread ON sys_notification (issuer, subject, sent_at DESC, id DESC)
    WHERE delivery_status = 'DELIVERED' AND read_at IS NULL;

COMMENT ON TABLE sys_notification IS '个人站内消息与投递记录，不保存凭据、角色名称或任意跳转地址';
COMMENT ON COLUMN sys_notification.id IS '站内消息标识';
COMMENT ON COLUMN sys_notification.create_time IS '创建时间';
COMMENT ON COLUMN sys_notification.issuer IS '接收人的身份签发者';
COMMENT ON COLUMN sys_notification.subject IS '接收人的稳定主体标识';
COMMENT ON COLUMN sys_notification.kind IS '受控消息来源与事件类型';
COMMENT ON COLUMN sys_notification.source_id IS '角色或个人令牌的内部记录标识';
COMMENT ON COLUMN sys_notification.granted_at IS '角色授权时间，用于区分重复授权';
COMMENT ON COLUMN sys_notification.delivery_status IS '投递结果，已投递、按偏好静默或失败';
COMMENT ON COLUMN sys_notification.attempts IS '投递尝试次数';
COMMENT ON COLUMN sys_notification.sent_at IS '投递处理时间';
COMMENT ON COLUMN sys_notification.read_at IS '首次阅读时间，空值表示未读';
