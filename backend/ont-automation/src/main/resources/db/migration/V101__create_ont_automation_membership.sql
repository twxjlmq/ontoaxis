CREATE TABLE ont_automation_membership (
    rule_id uuid PRIMARY KEY,
    release_no bigint NOT NULL,
    members jsonb NOT NULL CHECK(jsonb_typeof(members)='object'),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (rule_id,release_no) REFERENCES ont_automation_release(rule_id,release_no)
);
COMMENT ON TABLE ont_automation_membership IS '对象集合最近一次完整采样，用于进入和退出判断';
COMMENT ON COLUMN ont_automation_membership.rule_id IS '自动化规则';
COMMENT ON COLUMN ont_automation_membership.release_no IS '采样对应的发布序号';
COMMENT ON COLUMN ont_automation_membership.members IS '对象标识到命中版本的映射，不保存对象属性';
COMMENT ON COLUMN ont_automation_membership.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_automation_membership.creator IS '创建人名称';
COMMENT ON COLUMN ont_automation_membership.create_time IS '创建时间';
COMMENT ON COLUMN ont_automation_membership.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_automation_membership.updater IS '更新人名称';
COMMENT ON COLUMN ont_automation_membership.update_time IS '更新时间';
