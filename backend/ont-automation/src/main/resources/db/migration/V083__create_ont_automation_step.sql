CREATE TABLE ont_automation_step (
    run_id uuid NOT NULL REFERENCES ont_automation_run(id),
    position_no int NOT NULL CHECK(position_no BETWEEN 1 AND 20),
    step_key varchar(64) NOT NULL,
    name varchar(100) NOT NULL,
    kind varchar(16) NOT NULL,
    effect_id uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    status varchar(16) NOT NULL DEFAULT 'READY',
    message varchar(256) NOT NULL DEFAULT '等待执行',
    output_value text,
    object_version bigint,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (run_id,position_no),
    UNIQUE(run_id,step_key),
    CHECK(kind IN ('FUNCTION','ACTION','APPROVAL','NOTIFY')),
    CHECK(status IN ('READY','PENDING','FAILED','SUCCEEDED','SENT','SKIPPED','REJECTED'))
);
COMMENT ON TABLE ont_automation_step IS '自动化运行的有序步骤进度与恢复所需的最小状态';
COMMENT ON COLUMN ont_automation_step.run_id IS '运行标识';
COMMENT ON COLUMN ont_automation_step.position_no IS '步骤顺序';
COMMENT ON COLUMN ont_automation_step.step_key IS '步骤引用编码';
COMMENT ON COLUMN ont_automation_step.name IS '步骤名称';
COMMENT ON COLUMN ont_automation_step.kind IS '效果种类';
COMMENT ON COLUMN ont_automation_step.effect_id IS '动作或通知的独立幂等标识';
COMMENT ON COLUMN ont_automation_step.status IS '步骤状态';
COMMENT ON COLUMN ont_automation_step.message IS '受控执行摘要';
COMMENT ON COLUMN ont_automation_step.output_value IS '后续步骤依赖的临时计算值，终结时清空';
COMMENT ON COLUMN ont_automation_step.object_version IS '本步写入同一触发对象后的版本';
COMMENT ON COLUMN ont_automation_step.creator_id IS '创建者标识';
COMMENT ON COLUMN ont_automation_step.creator IS '创建人';
COMMENT ON COLUMN ont_automation_step.create_time IS '创建时间';
COMMENT ON COLUMN ont_automation_step.updater_id IS '修改者标识';
COMMENT ON COLUMN ont_automation_step.updater IS '修改人';
COMMENT ON COLUMN ont_automation_step.update_time IS '修改时间';
