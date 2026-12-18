ALTER TABLE sys_identity ADD COLUMN automation_notifications boolean NOT NULL DEFAULT true;
COMMENT ON COLUMN sys_identity.automation_notifications IS '接收本人自动化设置的站内通知';
