CREATE TABLE ont_workshop_lineage_view (
    view_id uuid NOT NULL,
    version bigint NOT NULL,
    issuer text NOT NULL,
    title varchar(50) NOT NULL,
    layout jsonb,
    recipient varchar(255) NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY(view_id,version)
);
COMMENT ON TABLE ont_workshop_lineage_view IS '工作流血缘画面和只读共享修订';
COMMENT ON COLUMN ont_workshop_lineage_view.view_id IS '工作流画面标识';
COMMENT ON COLUMN ont_workshop_lineage_view.version IS '不可变画面版本';
COMMENT ON COLUMN ont_workshop_lineage_view.issuer IS '身份签发方';
COMMENT ON COLUMN ont_workshop_lineage_view.title IS '名称';
COMMENT ON COLUMN ont_workshop_lineage_view.layout IS '节点位置和展示选项，删除记录为空';
COMMENT ON COLUMN ont_workshop_lineage_view.recipient IS '同身份域最新版本只读接收人，空为私有';
COMMENT ON COLUMN ont_workshop_lineage_view.creator_id IS '版本创建人标识';
COMMENT ON COLUMN ont_workshop_lineage_view.creator IS '版本创建人';
COMMENT ON COLUMN ont_workshop_lineage_view.create_time IS '保存时间';

CREATE INDEX ont_workshop_lineage_owner ON ont_workshop_lineage_view(issuer,creator_id,create_time DESC);
CREATE INDEX ont_workshop_lineage_recipient ON ont_workshop_lineage_view(issuer,recipient,create_time DESC) WHERE recipient<>'';
