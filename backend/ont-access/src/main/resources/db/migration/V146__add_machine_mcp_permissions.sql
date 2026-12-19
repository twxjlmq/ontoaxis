ALTER TABLE ont_access_credential
    ADD COLUMN mcp_tools varchar(1024) NOT NULL DEFAULT '',
    ADD COLUMN mcp_resources text NOT NULL DEFAULT '',
    ADD CONSTRAINT ck_machine_mcp_only CHECK (client_id IS NOT NULL OR (mcp_tools = '' AND mcp_resources = ''));

COMMENT ON COLUMN ont_access_credential.mcp_tools IS '机器应用显式授权的 MCP 工具，空值拒绝所有工具';
COMMENT ON COLUMN ont_access_credential.mcp_resources IS '机器应用允许的资源与发布版本，空值拒绝所有资源';
