CREATE TABLE sys_identity (
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    updater_id varchar(50),
    updater varchar(25),
    update_time timestamp,
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    username varchar(255) NOT NULL DEFAULT '',
    display_name varchar(255) NOT NULL DEFAULT '',
    suspended boolean NOT NULL DEFAULT false,
    access_version bigint NOT NULL DEFAULT 0,
    time_zone varchar(64),
    role_notifications boolean NOT NULL DEFAULT true,
    token_notifications boolean NOT NULL DEFAULT true,
    UNIQUE (issuer, subject)
);

COMMENT ON TABLE sys_identity IS '可信登录验证后的最小身份目录，不保存密码或令牌';
COMMENT ON COLUMN sys_identity.issuer IS '经过验证的可信身份签发者';
COMMENT ON COLUMN sys_identity.subject IS '身份源内稳定主体标识，与签发者组合唯一';
COMMENT ON COLUMN sys_identity.display_name IS '最近验证的姓名或昵称，仅供显示及检索，缺失时为空字符串';
COMMENT ON COLUMN sys_identity.username IS '最近验证的登录用户名，缺失时为空字符串';
COMMENT ON COLUMN sys_identity.create_time IS '创建时间';
COMMENT ON COLUMN sys_identity.creator IS '创建人';
COMMENT ON COLUMN sys_identity.creator_id IS '创建人ID';
COMMENT ON COLUMN sys_identity.id IS '身份映射独立ID';
COMMENT ON COLUMN sys_identity.updater_id IS '最近变更本地身份信息的操作人标识';
COMMENT ON COLUMN sys_identity.updater IS '最近变更本地身份信息的操作人';
COMMENT ON COLUMN sys_identity.update_time IS '本地身份记录最近变更时间，未记录时展示创建时间';
COMMENT ON COLUMN sys_identity.suspended IS '仅暂停本枢访问，不改变上游身份';
COMMENT ON COLUMN sys_identity.access_version IS '本地访问状态版本';
COMMENT ON COLUMN sys_identity.time_zone IS '个人时区，空值表示跟随设备';
COMMENT ON COLUMN sys_identity.role_notifications IS '接收本人角色变动提醒';
COMMENT ON COLUMN sys_identity.token_notifications IS '接收本人个人令牌变动提醒';
