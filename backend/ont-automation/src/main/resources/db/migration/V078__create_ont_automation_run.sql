CREATE TABLE ont_automation_run (
    id uuid PRIMARY KEY,
    action_request_id uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    rule_id uuid NOT NULL,
    release_no bigint NOT NULL,
    position_no bigint NOT NULL,
    event_id uuid NOT NULL,
    event_version bigint NOT NULL,
    kind varchar(16) NOT NULL,
    status varchar(16) NOT NULL CHECK(status IN ('QUEUED','RUNNING','SUCCEEDED','SKIPPED','PENDING','RETRY','DEAD')),
    message varchar(256) NOT NULL,
    function_status varchar(16) NOT NULL,
    action_status varchar(16) NOT NULL,
    notification_status varchar(16) NOT NULL,
    attempts integer NOT NULL DEFAULT 0,
    failures integer NOT NULL DEFAULT 0,
    ready_at timestamptz NOT NULL DEFAULT now(),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (rule_id,release_no) REFERENCES ont_automation_release(rule_id,release_no),
    UNIQUE(rule_id,event_id,event_version)
);
CREATE INDEX ont_automation_history ON ont_automation_run(rule_id,create_time DESC,id);
CREATE INDEX ont_automation_due ON ont_automation_run(ready_at,id)
    WHERE status IN ('QUEUED','RUNNING','RETRY','PENDING');
COMMENT ON TABLE ont_automation_run IS '自动化运行、步骤进度与接管租约，仅引用事件和规则版本';
COMMENT ON COLUMN ont_automation_run.id IS '运行标识，兼作本人通知幂等键';
COMMENT ON COLUMN ont_automation_run.action_request_id IS '仅供内部动作提交、审批跟进和回环判断的独立幂等标识';
COMMENT ON COLUMN ont_automation_run.rule_id IS '自动化规则';
COMMENT ON COLUMN ont_automation_run.release_no IS '触发时规则发布号';
COMMENT ON COLUMN ont_automation_run.position_no IS '来源的独立消费位置';
COMMENT ON COLUMN ont_automation_run.event_id IS '对象或数据集标识';
COMMENT ON COLUMN ont_automation_run.event_version IS '来源版本';
COMMENT ON COLUMN ont_automation_run.kind IS '触发事件种类';
COMMENT ON COLUMN ont_automation_run.status IS '执行状态';
COMMENT ON COLUMN ont_automation_run.message IS '当前步骤或受控错误摘要';
COMMENT ON COLUMN ont_automation_run.function_status IS '函数步骤状态';
COMMENT ON COLUMN ont_automation_run.action_status IS '动作及审核状态';
COMMENT ON COLUMN ont_automation_run.notification_status IS '通知步骤状态';
COMMENT ON COLUMN ont_automation_run.attempts IS '累计领取次数及租约代数';
COMMENT ON COLUMN ont_automation_run.failures IS '本轮连续失败次数';
COMMENT ON COLUMN ont_automation_run.ready_at IS '下次可领取或租约到期时间';
COMMENT ON COLUMN ont_automation_run.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_automation_run.creator IS '创建人';
COMMENT ON COLUMN ont_automation_run.create_time IS '创建时间';
COMMENT ON COLUMN ont_automation_run.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_automation_run.updater IS '更新人';
COMMENT ON COLUMN ont_automation_run.update_time IS '更新时间';
