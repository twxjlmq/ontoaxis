INSERT INTO sys_permission(code,name) VALUES ('lineage:view:write','保存及共享工作流血缘视图')
ON CONFLICT (code) DO NOTHING;
