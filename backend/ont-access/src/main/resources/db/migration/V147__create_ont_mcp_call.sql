CREATE TABLE ont_mcp_call (
    id varchar(50) PRIMARY KEY,
    credential_id varchar(50) NOT NULL REFERENCES ont_access_credential(id),
    tool varchar(64) NOT NULL,
    status varchar(16) NOT NULL CHECK (status IN ('SUCCESS','DENIED','FAILED')),
    duration_ms bigint NOT NULL CHECK (duration_ms >= 0),
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp
);
CREATE INDEX idx_mcp_call_recent ON ont_mcp_call(credential_id,create_time DESC,id DESC);

COMMENT ON TABLE ont_mcp_call IS '机器应用 MCP 调用记录，不保存入参和结果';
COMMENT ON COLUMN ont_mcp_call.id IS '调用标识';
COMMENT ON COLUMN ont_mcp_call.credential_id IS '接入应用凭据标识';
COMMENT ON COLUMN ont_mcp_call.tool IS '工具名';
COMMENT ON COLUMN ont_mcp_call.status IS '调用状态';
COMMENT ON COLUMN ont_mcp_call.duration_ms IS '执行毫秒数';
COMMENT ON COLUMN ont_mcp_call.creator_id IS '调用主体标识';
COMMENT ON COLUMN ont_mcp_call.creator IS '调用主体名称';
COMMENT ON COLUMN ont_mcp_call.create_time IS '记录时间';
