CREATE TABLE ont_automation_release (
    rule_id uuid NOT NULL REFERENCES ont_automation_rule(id),
    release_no bigint NOT NULL CHECK (release_no > 0),
    version bigint NOT NULL CHECK (version > 0),
    definition jsonb NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (rule_id,release_no),
    UNIQUE (rule_id,version)
);
COMMENT ON TABLE ont_automation_release IS '事件执行引用的自动化规则不可变发布快照';
COMMENT ON COLUMN ont_automation_release.rule_id IS '自动化规则标识';
COMMENT ON COLUMN ont_automation_release.release_no IS '发布序号';
COMMENT ON COLUMN ont_automation_release.version IS '发布时的工作版本';
COMMENT ON COLUMN ont_automation_release.definition IS '通过触发条件及效果校验的发布定义';
COMMENT ON COLUMN ont_automation_release.creator_id IS '发布人标识';
COMMENT ON COLUMN ont_automation_release.creator IS '发布人名称';
COMMENT ON COLUMN ont_automation_release.create_time IS '发布时间';
