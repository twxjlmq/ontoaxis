INSERT INTO sys_permission(code, name) VALUES
    ('system:operation-log:read', '查看操作日志'),
    ('system:login-log:read', '查看登录日志'),
    ('system:security-log:read', '查看安全审计')
ON CONFLICT (code) DO NOTHING;

WITH pages(entry_code, name, icon, sort_order, route_path, permission_code) AS (
    VALUES ('system.operation-logs', '操作日志', 'lucide:scroll-text', 70, '/system/operation-logs', 'system:operation-log:read'),
           ('system.login-logs', '登录日志', 'lucide:log-in', 80, '/system/login-logs', 'system:login-log:read'),
           ('system.security-logs', '安全审计', 'lucide:shield-check', 90, '/system/security-logs', 'system:security-log:read')
), parent AS (
    SELECT id FROM sys_menu WHERE menu_type = 'APPLICATION' AND parent_id IS NULL
    ORDER BY CASE WHEN id = 'system' THEN 0 ELSE 1 END, enabled DESC, sort_order, id LIMIT 1
), inserted AS (
    INSERT INTO sys_menu(id, parent_id, menu_type, name, icon, sort_order, enabled, entry_code)
    SELECT gen_random_uuid()::text, parent.id, 'PAGE', p.name, p.icon, p.sort_order, true, p.entry_code
    FROM pages p CROSS JOIN parent
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu_route WHERE route_path = p.route_path)
    RETURNING id, entry_code
)
INSERT INTO sys_menu_route(menu_id, route_path, access_permission_code)
SELECT i.id, p.route_path, p.permission_code FROM inserted i JOIN pages p USING(entry_code);
