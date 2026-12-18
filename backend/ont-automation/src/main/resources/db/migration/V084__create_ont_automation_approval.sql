CREATE TABLE ont_automation_approval (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    run_id uuid NOT NULL REFERENCES ont_automation_run(id),
    step_key varchar(64) NOT NULL,
    step_name varchar(100) NOT NULL,
    issuer varchar(512) NOT NULL,
    reviewers jsonb NOT NULL,
    level_no integer NOT NULL DEFAULT 1,
    status varchar(10) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    decisions jsonb NOT NULL DEFAULT '[]'::jsonb,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    UNIQUE(run_id,step_key),
    CHECK (jsonb_typeof(reviewers)='array' AND jsonb_array_length(reviewers) BETWEEN 1 AND 10),
    CHECK (level_no BETWEEN 1 AND jsonb_array_length(reviewers)),
    CHECK (NOT (reviewers @> jsonb_build_array(creator_id))),
    CHECK (jsonb_typeof(decisions)='array' AND
           jsonb_array_length(decisions)=level_no-CASE WHEN status='PENDING' THEN 1 ELSE 0 END),
    CHECK (status<>'APPROVED' OR level_no=jsonb_array_length(reviewers))
);
CREATE INDEX ont_automation_approval_current
    ON ont_automation_approval(issuer,(reviewers->>(level_no-1)),create_time DESC,id) WHERE status='PENDING';
CREATE INDEX ont_automation_approval_owner ON ont_automation_approval(issuer,creator_id,create_time DESC,id);
CREATE INDEX ont_automation_approval_history ON ont_automation_approval USING gin(decisions jsonb_path_ops);
COMMENT ON TABLE ont_automation_approval IS '自动化固定版本的顺序审批，每次运行每个审批步骤唯一';
COMMENT ON COLUMN ont_automation_approval.id IS '审批请求标识';
COMMENT ON COLUMN ont_automation_approval.run_id IS '关联固定规则版本与来源事件的运行标识';
COMMENT ON COLUMN ont_automation_approval.step_key IS '规则版本内的稳定步骤编码';
COMMENT ON COLUMN ont_automation_approval.step_name IS '申请时的审批步骤名称';
COMMENT ON COLUMN ont_automation_approval.issuer IS '申请人和审批人共同的身份签发者';
COMMENT ON COLUMN ont_automation_approval.reviewers IS '按审批顺序固定的处理人主体标识数组';
COMMENT ON COLUMN ont_automation_approval.level_no IS '当前处理层级，从一开始，结束时保留最后处理层级';
COMMENT ON COLUMN ont_automation_approval.status IS '待审批、已通过或已拒绝';
COMMENT ON COLUMN ont_automation_approval.decisions IS '按层级追加的处理人、决定、意见和时间';
COMMENT ON COLUMN ont_automation_approval.creator_id IS '申请人主体标识';
COMMENT ON COLUMN ont_automation_approval.creator IS '申请人姓名';
COMMENT ON COLUMN ont_automation_approval.create_time IS '提交审批时间';
COMMENT ON COLUMN ont_automation_approval.updater_id IS '最近处理人主体标识';
COMMENT ON COLUMN ont_automation_approval.updater IS '最近处理人姓名';
COMMENT ON COLUMN ont_automation_approval.update_time IS '最近处理时间';
