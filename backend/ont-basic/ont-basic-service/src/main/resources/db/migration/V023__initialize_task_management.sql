INSERT INTO sys_resource_lock(lock_key) VALUES ('task:queue');
INSERT INTO sys_permission(code, name) VALUES
    ('system:task:read', '查看任务'),
    ('system:task:create', '检查目录连接'),
    ('system:task:update', '重试或终止任务')
ON CONFLICT (code) DO NOTHING;

WITH page AS (
    INSERT INTO sys_menu(id, parent_id, menu_type, name, icon, sort_order, enabled)
    VALUES (gen_random_uuid()::text, 'system', 'PAGE', '任务管理', 'lucide:list-checks', 110, true)
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id, route_path, access_permission_code)
SELECT id, '/system/tasks', 'system:task:read' FROM page;

INSERT INTO sys_menu_operation(menu_id, operation_type_id, name, permission_code, enabled, sort_order)
SELECT r.menu_id, t.id, CASE WHEN t.code = 'create' THEN '检查目录连接' ELSE '重试或终止任务' END,
       'system:task:' || t.code, true, t.sort_order
FROM sys_menu_route r JOIN sys_operation_type t ON t.code IN ('create', 'update')
WHERE r.route_path = '/system/tasks' AND r.access_permission_code = 'system:task:read'
ON CONFLICT (menu_id, operation_type_id) DO NOTHING;
