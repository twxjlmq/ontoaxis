INSERT INTO sys_permission(code, name) VALUES
    ('system:machine-application:read', '查看机器应用'),
    ('system:machine-application:create', '新增机器应用'),
    ('system:machine-application:update', '修改机器应用')
ON CONFLICT (code) DO NOTHING;

WITH pages(entry_code, name, icon, sort_order, route_path, permission_code) AS (
    VALUES ('system.machine-applications', '机器应用', 'lucide:blocks', 100, '/system/machine-applications', 'system:machine-application:read')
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

INSERT INTO sys_menu_operation(menu_id, operation_type_id, name, permission_code, enabled, sort_order)
SELECT r.menu_id, t.id, CASE WHEN t.code = 'create' THEN '新增机器应用' ELSE '修改机器应用' END,
       'system:machine-application:' || t.code, true, t.sort_order
FROM sys_menu_route r JOIN sys_operation_type t ON t.code IN ('create', 'update')
WHERE r.route_path = '/system/machine-applications' AND r.access_permission_code = 'system:machine-application:read'
ON CONFLICT (menu_id, operation_type_id) DO NOTHING;
