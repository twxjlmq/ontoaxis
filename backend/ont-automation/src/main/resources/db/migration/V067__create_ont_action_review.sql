CREATE TABLE ont_action_review (
    id uuid PRIMARY KEY,
    issuer varchar(1024) NOT NULL,
    reviewer varchar(255) NOT NULL,
    name text NOT NULL,
    summary text NOT NULL,
    status varchar(10) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    comment varchar(500) NOT NULL DEFAULT '',
    decided_at timestamptz,
    execution_message text NOT NULL DEFAULT '',
    execution_status varchar(10) NOT NULL DEFAULT 'PENDING' CHECK (execution_status IN ('PENDING','SUCCEEDED','FAILED','REJECTED')),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    CHECK (creator_id <> reviewer),
    CHECK ((status='PENDING') = (decided_at IS NULL)),
    CHECK (status<>'PENDING' OR execution_status='PENDING')
);
CREATE INDEX ont_action_review_inbox ON ont_action_review(issuer, reviewer, create_time DESC, id);
CREATE INDEX ont_action_review_outbox ON ont_action_review(issuer, creator_id, create_time DESC, id);
COMMENT ON TABLE ont_action_review IS '绑定不可变动作请求的单人审核待办和处理记录';
COMMENT ON COLUMN ont_action_review.id IS '动作请求标识';
COMMENT ON COLUMN ont_action_review.issuer IS '身份签发者';
COMMENT ON COLUMN ont_action_review.reviewer IS '指定处理人主体';
COMMENT ON COLUMN ont_action_review.name IS '动作名称快照';
COMMENT ON COLUMN ont_action_review.summary IS '变更范围摘要';
COMMENT ON COLUMN ont_action_review.status IS '审核结论';
COMMENT ON COLUMN ont_action_review.comment IS '处理意见';
COMMENT ON COLUMN ont_action_review.decided_at IS '审核时间';
COMMENT ON COLUMN ont_action_review.execution_status IS '动作执行状态';
COMMENT ON COLUMN ont_action_review.creator_id IS '申请人主体';
COMMENT ON COLUMN ont_action_review.creator IS '申请人';
COMMENT ON COLUMN ont_action_review.create_time IS '申请时间';
COMMENT ON COLUMN ont_action_review.updater_id IS '最近修改人主体';
COMMENT ON COLUMN ont_action_review.updater IS '最近修改人';
COMMENT ON COLUMN ont_action_review.update_time IS '更新时间';
COMMENT ON COLUMN ont_action_review.execution_message IS '动作执行提示';
