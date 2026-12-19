INSERT INTO sys_permission(code,name) VALUES ('object:type:security','配置对象类型安全策略')
ON CONFLICT (code) DO NOTHING;
