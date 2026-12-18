ALTER TABLE sys_notification
    DROP CONSTRAINT sys_notification_kind_check,
    ADD CONSTRAINT sys_notification_kind_check CHECK (
        kind IN ('ROLE_ASSIGNED','ROLE_REVOKED','TOKEN_CREATED','TOKEN_ROTATED','TOKEN_REVOKED','AUTOMATION')
    ),
    ADD COLUMN automation_text varchar(300),
    ADD CONSTRAINT sys_notification_automation_text CHECK ((kind = 'AUTOMATION') = (automation_text IS NOT NULL));

COMMENT ON COLUMN sys_notification.source_id IS '角色、个人令牌或自动化运行标识';
COMMENT ON COLUMN sys_notification.automation_text IS '规则负责人配置的本人提示文本，不含事件数据';
