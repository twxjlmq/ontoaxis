-- 系统参数由代码声明约束与默认值，数据库只记录明确保存的覆盖值。
INSERT INTO sys_parameter(code) VALUES ('dictionary.item-limit'), ('operation-type.limit');

INSERT INTO sys_permission(code, name) VALUES
    ('system:dictionary:read', '查看字典'),
    ('system:dictionary:create', '新增字典'),
    ('system:dictionary:update', '修改字典'),
    ('system:dictionary:delete', '删除字典'),
    ('system:dictionary:publish', '发布字典'),
    ('system:parameter:read', '查看系统参数'),
    ('system:parameter:update', '修改系统参数')
ON CONFLICT (code) DO NOTHING;

-- 沿用实际系统管理应用，保留用户已有的路由和授权。
WITH pages(entry_code, name, icon, sort_order, route_path, permission_code) AS (
    VALUES ('system.dictionaries', '字典管理', 'lucide:book-open', 40, '/system/dictionaries', 'system:dictionary:read'),
           ('system.parameters', '系统参数', 'lucide:sliders-horizontal', 50, '/system/parameters', 'system:parameter:read')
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
SELECT r.menu_id, t.id, t.name, 'system:' || binding.resource || ':' || t.code, true, t.sort_order
FROM (VALUES ('/system/dictionaries', 'dictionary'), ('/system/parameters', 'parameter')) binding(path, resource)
JOIN sys_menu_route r ON r.route_path = binding.path AND r.access_permission_code = 'system:' || binding.resource || ':read'
JOIN sys_operation_type t ON t.code = 'update' OR (binding.resource = 'dictionary' AND t.code IN ('create', 'delete', 'publish'))
ON CONFLICT (menu_id, operation_type_id) DO NOTHING;
