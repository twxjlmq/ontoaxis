CREATE TABLE ont_task (
    id varchar(50) PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    owner_name varchar(255) NOT NULL,
    task_type varchar(80) NOT NULL,
    input_ref varchar(128) NOT NULL,
    request_key varchar(50) NOT NULL,
    state varchar(32) NOT NULL,
    stage varchar(80) NOT NULL,
    progress integer NOT NULL CHECK (progress BETWEEN 0 AND 100),
    attempt integer NOT NULL CHECK (attempt BETWEEN 0 AND 3),
    version bigint NOT NULL,
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    started_at timestamptz,
    finished_at timestamptz,
    lease_until timestamptz,
    error_code varchar(64),
    result_ref varchar(128),
    history text NOT NULL,
    UNIQUE (issuer, subject, task_type, request_key)
);
CREATE INDEX ont_task_owner_idx ON ont_task(issuer, subject, created_at DESC, id DESC);
CREATE INDEX ont_task_claim_idx ON ont_task(state, lease_until, created_at, id) WHERE finished_at IS NULL;
COMMENT ON TABLE ont_task IS '后台任务，发起人与执行人相同，ID 兼作跟踪标识';
COMMENT ON COLUMN ont_task.id IS '标识';
COMMENT ON COLUMN ont_task.issuer IS '签发者';
COMMENT ON COLUMN ont_task.subject IS '发起兼执行主体';
COMMENT ON COLUMN ont_task.owner_name IS '发起人';
COMMENT ON COLUMN ont_task.task_type IS '任务类型';
COMMENT ON COLUMN ont_task.input_ref IS '版本化输入';
COMMENT ON COLUMN ont_task.request_key IS '幂等键';
COMMENT ON COLUMN ont_task.state IS '状态';
COMMENT ON COLUMN ont_task.stage IS '阶段';
COMMENT ON COLUMN ont_task.progress IS '进度百分比';
COMMENT ON COLUMN ont_task.attempt IS '领取次数';
COMMENT ON COLUMN ont_task.version IS '版本';
COMMENT ON COLUMN ont_task.created_at IS '创建时间';
COMMENT ON COLUMN ont_task.updated_at IS '更新时间';
COMMENT ON COLUMN ont_task.started_at IS '当前尝试开始时间';
COMMENT ON COLUMN ont_task.finished_at IS '结束时间';
COMMENT ON COLUMN ont_task.lease_until IS '租约截止时间';
COMMENT ON COLUMN ont_task.error_code IS '错误码';
COMMENT ON COLUMN ont_task.result_ref IS '结果摘要';
COMMENT ON COLUMN ont_task.history IS '运行记录';
COMMENT ON COLUMN ont_task.creator_id IS '任务提交人标识，超出字段容量时为空';
COMMENT ON COLUMN ont_task.creator IS '任务提交人姓名，未记录姓名时为空';
COMMENT ON COLUMN ont_task.create_time IS '任务首次提交时间，不因服务端执行和重试而变化';
