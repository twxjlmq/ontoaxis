INSERT INTO sys_permission(code, name) VALUES
    ('system:directory:read', '查看用户目录'),
    ('system:directory:update', '调整本地访问')
ON CONFLICT (code) DO NOTHING;

WITH pages(entry_code, name, icon, sort_order, route_path, permission_code) AS (
    VALUES ('system.directory', '用户与组织', 'lucide:users', 60, '/system/directory', 'system:directory:read')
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
SELECT r.menu_id, t.id, '调整本地访问', 'system:directory:update', true, t.sort_order
FROM sys_menu_route r JOIN sys_operation_type t ON t.code = 'update'
WHERE r.route_path = '/system/directory' AND r.access_permission_code = 'system:directory:read'
ON CONFLICT (menu_id, operation_type_id) DO NOTHING;
