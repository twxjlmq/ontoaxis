CREATE TABLE ont_aip_chat (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    title varchar(100) NOT NULL,
    version bigint NOT NULL DEFAULT 1 CHECK (version BETWEEN 1 AND 51),
    reservation uuid,
    reserved_until timestamptz,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    CHECK ((reservation IS NULL) = (reserved_until IS NULL))
);
CREATE INDEX ont_aip_chat_owner ON ont_aip_chat(issuer,subject,update_time DESC,id);
COMMENT ON TABLE ont_aip_chat IS '个人智能助手会话及并发控制';
COMMENT ON COLUMN ont_aip_chat.id IS '会话标识';
COMMENT ON COLUMN ont_aip_chat.issuer IS '会话身份签发方';
COMMENT ON COLUMN ont_aip_chat.subject IS '会话负责人主体';
COMMENT ON COLUMN ont_aip_chat.title IS '会话标题';
COMMENT ON COLUMN ont_aip_chat.version IS '会话乐观版本';
COMMENT ON COLUMN ont_aip_chat.reservation IS '当前执行令牌';
COMMENT ON COLUMN ont_aip_chat.reserved_until IS '执行令牌过期时间';
COMMENT ON COLUMN ont_aip_chat.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_aip_chat.creator IS '创建人名称';
COMMENT ON COLUMN ont_aip_chat.create_time IS '创建时间';
COMMENT ON COLUMN ont_aip_chat.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_aip_chat.updater IS '更新人名称';
COMMENT ON COLUMN ont_aip_chat.update_time IS '更新时间';
