CREATE TABLE ont_workshop_app (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    definition jsonb NOT NULL,
    version bigint NOT NULL DEFAULT 1 CHECK (version > 0),
    latest_release bigint NOT NULL DEFAULT 0 CHECK (latest_release >= 0 AND latest_release < version),
    changed boolean NOT NULL DEFAULT true,
    deleted_at timestamptz,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    CHECK (changed OR latest_release > 0)
);
CREATE INDEX ont_workshop_app_list ON ont_workshop_app(issuer,subject,update_time DESC,id)
    WHERE deleted_at IS NULL;
COMMENT ON TABLE ont_workshop_app IS '业务应用工作定义及当前发布指针';
COMMENT ON COLUMN ont_workshop_app.id IS '业务应用标识';
COMMENT ON COLUMN ont_workshop_app.issuer IS '所属身份签发方';
COMMENT ON COLUMN ont_workshop_app.subject IS '所属主体标识';
COMMENT ON COLUMN ont_workshop_app.definition IS '页面、分区、组件和变量的工作定义';
COMMENT ON COLUMN ont_workshop_app.version IS '保存、发布、回退及删除共用的乐观锁版本';
COMMENT ON COLUMN ont_workshop_app.latest_release IS '当前生效的发布序号，零表示尚未发布';
COMMENT ON COLUMN ont_workshop_app.changed IS '是否存在未发布内容，尚未发布时为真';
COMMENT ON COLUMN ont_workshop_app.deleted_at IS '删除时间，非空后不再提供编辑和运行入口';
COMMENT ON COLUMN ont_workshop_app.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_workshop_app.creator IS '创建人名称';
COMMENT ON COLUMN ont_workshop_app.create_time IS '创建时间';
COMMENT ON COLUMN ont_workshop_app.updater_id IS '最近修改人标识';
COMMENT ON COLUMN ont_workshop_app.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_workshop_app.update_time IS '最近修改时间';
