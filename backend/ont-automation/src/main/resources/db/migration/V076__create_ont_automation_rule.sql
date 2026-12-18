CREATE TABLE ont_automation_rule (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    owner_name varchar(25),
    definition jsonb NOT NULL,
    version bigint NOT NULL DEFAULT 1 CHECK (version > 0),
    latest_release bigint NOT NULL DEFAULT 0 CHECK (latest_release >= 0),
    published_version bigint NOT NULL DEFAULT 0 CHECK (published_version BETWEEN 0 AND version),
    enabled boolean NOT NULL DEFAULT false,
    cursor_no bigint NOT NULL DEFAULT 0 CHECK (cursor_no >= 0),
    next_poll_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    CHECK ((latest_release=0)=(published_version=0)),
    CHECK (NOT enabled OR latest_release>0),
    CHECK (deleted_at IS NULL OR latest_release=0)
);
CREATE INDEX ont_automation_rule_list ON ont_automation_rule(issuer,subject,update_time DESC,id) WHERE deleted_at IS NULL;
CREATE INDEX ont_automation_rule_poll ON ont_automation_rule(next_poll_at,id) WHERE enabled;
COMMENT ON TABLE ont_automation_rule IS '自动化工作定义、当前发布序号及启停状态';
COMMENT ON COLUMN ont_automation_rule.id IS '自动化规则标识';
COMMENT ON COLUMN ont_automation_rule.issuer IS '执行身份签发方';
COMMENT ON COLUMN ont_automation_rule.subject IS '负责人暨执行主体';
COMMENT ON COLUMN ont_automation_rule.owner_name IS '负责人显示名';
COMMENT ON COLUMN ont_automation_rule.definition IS '条件、触发源及效果的工作定义';
COMMENT ON COLUMN ont_automation_rule.version IS '保存、发布和状态变更共用的乐观锁版本';
COMMENT ON COLUMN ont_automation_rule.latest_release IS '最新发布序号，零表示尚未发布';
COMMENT ON COLUMN ont_automation_rule.published_version IS '与最新发布定义一致的最近工作版本';
COMMENT ON COLUMN ont_automation_rule.enabled IS '是否接受新事件';
COMMENT ON COLUMN ont_automation_rule.cursor_no IS '最近接收的触发源事件位置，发布时从当前水位开始';
COMMENT ON COLUMN ont_automation_rule.next_poll_at IS '下次拉取触发源事件的时间';
COMMENT ON COLUMN ont_automation_rule.deleted_at IS '未发布草稿的删除时间';
COMMENT ON COLUMN ont_automation_rule.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_automation_rule.creator IS '创建人名称';
COMMENT ON COLUMN ont_automation_rule.create_time IS '创建时间';
COMMENT ON COLUMN ont_automation_rule.updater_id IS '最近修改人标识';
COMMENT ON COLUMN ont_automation_rule.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_automation_rule.update_time IS '最近修改时间';
