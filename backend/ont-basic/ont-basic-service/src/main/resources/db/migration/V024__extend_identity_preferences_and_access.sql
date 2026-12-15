ALTER TABLE sys_identity
    ADD COLUMN suspended boolean NOT NULL DEFAULT false,
    ADD COLUMN access_version bigint NOT NULL DEFAULT 0,
    ADD COLUMN time_zone varchar(64);
COMMENT ON COLUMN sys_identity.suspended IS '仅暂停本枢访问，不改变上游身份';
COMMENT ON COLUMN sys_identity.access_version IS '本地访问状态版本';
COMMENT ON COLUMN sys_identity.time_zone IS '个人时区，空值表示跟随设备';
