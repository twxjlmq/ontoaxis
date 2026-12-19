CREATE TABLE ont_aip_mcp_confirmation (
    id uuid PRIMARY KEY,
    issuer text NOT NULL,
    subject text NOT NULL,
    credential_id uuid NOT NULL,
    credential_version bigint NOT NULL,
    request_id uuid NOT NULL,
    action_id uuid NOT NULL,
    action_version bigint NOT NULL,
    name text NOT NULL,
    effect text NOT NULL,
    approval_required boolean NOT NULL,
    command jsonb,
    digest bytea NOT NULL,
    status text NOT NULL CHECK (status IN ('WAITING_CONFIRMATION','SUBMITTED','REJECTED','EXPIRED')),
    expires_at timestamptz NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    UNIQUE (credential_id, request_id),
    CHECK ((status='WAITING_CONFIRMATION') = (command IS NOT NULL))
);
CREATE INDEX idx_mcp_confirmation_pending ON ont_aip_mcp_confirmation(issuer,subject,create_time DESC,id)
WHERE status='WAITING_CONFIRMATION';
CREATE INDEX idx_mcp_confirmation_expiry ON ont_aip_mcp_confirmation(expires_at)
WHERE status='WAITING_CONFIRMATION';
COMMENT ON TABLE ont_aip_mcp_confirmation IS '个人令牌发起的动作，须本人在系统内确认';
COMMENT ON COLUMN ont_aip_mcp_confirmation.id IS '服务端生成的确认标识，同时作为动作提交幂等标识';
COMMENT ON COLUMN ont_aip_mcp_confirmation.issuer IS '可信身份签发方';
COMMENT ON COLUMN ont_aip_mcp_confirmation.subject IS '令牌所有人主体标识';
COMMENT ON COLUMN ont_aip_mcp_confirmation.credential_id IS '原个人令牌标识';
COMMENT ON COLUMN ont_aip_mcp_confirmation.credential_version IS '原个人令牌版本';
COMMENT ON COLUMN ont_aip_mcp_confirmation.request_id IS '调用方重试标识，不能用来提交动作';
COMMENT ON COLUMN ont_aip_mcp_confirmation.action_id IS '动作标识';
COMMENT ON COLUMN ont_aip_mcp_confirmation.action_version IS '固定动作版本';
COMMENT ON COLUMN ont_aip_mcp_confirmation.name IS '发起时动作名称';
COMMENT ON COLUMN ont_aip_mcp_confirmation.effect IS '动作效果';
COMMENT ON COLUMN ont_aip_mcp_confirmation.approval_required IS '是否还需动作审批';
COMMENT ON COLUMN ont_aip_mcp_confirmation.command IS '原命令，确认或拒绝后清除，超期分批清除';
COMMENT ON COLUMN ont_aip_mcp_confirmation.digest IS '命令摘要，保证同一请求不可更改参数';
COMMENT ON COLUMN ont_aip_mcp_confirmation.status IS '等待本人确认、已提交、已拒绝或已过期';
COMMENT ON COLUMN ont_aip_mcp_confirmation.expires_at IS '确认截止时间';
COMMENT ON COLUMN ont_aip_mcp_confirmation.creator_id IS '发起人主体标识';
COMMENT ON COLUMN ont_aip_mcp_confirmation.creator IS '发起人显示名';
COMMENT ON COLUMN ont_aip_mcp_confirmation.create_time IS '发起时间';
COMMENT ON COLUMN ont_aip_mcp_confirmation.updater_id IS '最近操作人主体标识';
COMMENT ON COLUMN ont_aip_mcp_confirmation.updater IS '最近操作人显示名';
COMMENT ON COLUMN ont_aip_mcp_confirmation.update_time IS '最近操作时间';
