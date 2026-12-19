CREATE TABLE ont_object_security (
    type_id uuid PRIMARY KEY REFERENCES ont_object_type(id),
    version bigint NOT NULL CHECK (version > 0),
    type_version bigint NOT NULL CHECK (type_version > 0),
    enabled boolean NOT NULL,
    rules jsonb NOT NULL,
    masks jsonb NOT NULL,
    applications jsonb NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
COMMENT ON TABLE ont_object_security IS '对象类型的实例读取策略及字段脱敏规则';
COMMENT ON COLUMN ont_object_security.type_id IS '对象类型标识，所属身份源取自类型';
COMMENT ON COLUMN ont_object_security.version IS '策略乐观锁版本';
COMMENT ON COLUMN ont_object_security.type_version IS '策略核验时的类型版本，变化后暂停授权';
COMMENT ON COLUMN ont_object_security.enabled IS '启用后仅命中规则的主体和行可读';
COMMENT ON COLUMN ont_object_security.rules IS '主体、按组组合的属性条件与明文和脱敏属性清单';
COMMENT ON COLUMN ont_object_security.masks IS '各属性唯一的脱敏模板';
COMMENT ON COLUMN ont_object_security.applications IS '保存时核验的应用客户端与服务主体标识映射';
COMMENT ON COLUMN ont_object_security.creator_id IS '首次配置者主体标识';
COMMENT ON COLUMN ont_object_security.creator IS '首次配置者显示名';
COMMENT ON COLUMN ont_object_security.create_time IS '首次配置时间';
COMMENT ON COLUMN ont_object_security.updater_id IS '最近配置者主体标识';
COMMENT ON COLUMN ont_object_security.updater IS '最近配置者显示名';
COMMENT ON COLUMN ont_object_security.update_time IS '最近配置时间';
