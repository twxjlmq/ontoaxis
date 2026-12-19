INSERT INTO sys_permission(code,name) VALUES ('mcp:action:execute','确认 MCP 动作')
ON CONFLICT (code) DO NOTHING;
