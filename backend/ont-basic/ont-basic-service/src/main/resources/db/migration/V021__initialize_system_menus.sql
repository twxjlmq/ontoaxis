INSERT INTO sys_permission(code, name) VALUES
    ('system:role:read', '查看角色'),
    ('system:role:create', '新增角色'),
    ('system:role:update', '修改角色'),
    ('system:role:delete', '删除角色'),
    ('system:role:authorize', '配置授权角色'),
    ('system:role:members', '管理成员角色'),
    ('system:menu:read', '查看菜单'),
    ('system:menu:create', '新增菜单'),
    ('system:menu:update', '修改菜单'),
    ('system:menu:delete', '删除菜单'),
    ('system:operation-type:read', '查看操作类型'),
    ('system:operation-type:create', '新增操作类型'),
    ('system:operation-type:update', '修改操作类型'),
    ('system:operation-type:delete', '删除操作类型'),
    ('system:dictionary:read', '查看字典'),
    ('system:dictionary:create', '新增字典'),
    ('system:dictionary:update', '修改字典'),
    ('system:dictionary:delete', '删除字典'),
    ('system:parameter:read', '查看系统参数'),
    ('system:parameter:update', '修改系统参数'),
    ('system:directory:read', '查看用户目录'),
    ('system:directory:update', '调整本地访问'),
    ('system:operation-log:read', '查看操作日志'),
    ('system:login-log:read', '查看登录日志'),
    ('system:security-log:read', '查看安全审计'),
    ('system:machine-application:read', '查看机器应用'),
    ('system:machine-application:create', '新增机器应用'),
    ('system:machine-application:update', '修改机器应用');

INSERT INTO sys_menu(id, menu_type, name, icon, sort_order, enabled)
VALUES ('system', 'APPLICATION', '系统管理', 'Setting', 100, true);

WITH pages(id, name, icon, sort_order, route_path, permission_code) AS (
    VALUES ('access-roles', '角色授权', 'User', 10, '/system/roles', 'system:role:read'),
           ('system-menus', '菜单管理', 'Setting', 20, '/system/menus', 'system:menu:read'),
           ('system-operation-types', '操作类型', 'Setting', 30, '/system/operation-types', 'system:operation-type:read'),
           (gen_random_uuid()::text, '字典管理', 'lucide:book-open', 40, '/system/dictionaries', 'system:dictionary:read'),
           (gen_random_uuid()::text, '系统参数', 'lucide:sliders-horizontal', 50, '/system/parameters', 'system:parameter:read'),
           (gen_random_uuid()::text, '用户与组织', 'lucide:users', 60, '/system/directory', 'system:directory:read'),
           (gen_random_uuid()::text, '操作日志', 'lucide:scroll-text', 70, '/system/operation-logs', 'system:operation-log:read'),
           (gen_random_uuid()::text, '登录日志', 'lucide:log-in', 80, '/system/login-logs', 'system:login-log:read'),
           (gen_random_uuid()::text, '安全审计', 'lucide:shield-check', 90, '/system/security-logs', 'system:security-log:read'),
           (gen_random_uuid()::text, '应用接入管理', 'lucide:blocks', 100, '/system/machine-applications', 'system:machine-application:read')
), inserted AS (
    INSERT INTO sys_menu(id, parent_id, menu_type, name, icon, sort_order, enabled)
    SELECT id, 'system', 'PAGE', name, icon, sort_order, true FROM pages
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id, route_path, access_permission_code)
SELECT id, route_path, permission_code FROM pages JOIN inserted USING (id);

-- 只绑定页面明确支持的操作。未指定显示名或顺序时使用操作类型的定义。
WITH actions(resource, operation, name, sort_order) AS (
    VALUES ('role', 'create', NULL, 10),
           ('role', 'update', NULL, 20),
           ('role', 'delete', NULL, 30),
           ('role', 'authorize', NULL, 40),
           ('role', 'members', NULL, 50),
           ('menu', 'create', NULL, 10),
           ('menu', 'update', NULL, 20),
           ('menu', 'delete', NULL, 30),
           ('operation-type', 'create', NULL, 10),
           ('operation-type', 'update', NULL, 20),
           ('operation-type', 'delete', NULL, 30),
           ('dictionary', 'create', NULL, NULL),
           ('dictionary', 'update', NULL, NULL),
           ('dictionary', 'delete', NULL, NULL),
           ('parameter', 'update', NULL, NULL),
           ('directory', 'update', '调整本地访问', NULL),
           ('machine-application', 'create', '新增接入应用', NULL),
           ('machine-application', 'update', '修改接入应用', NULL)
)
INSERT INTO sys_menu_operation(menu_id, operation_type_id, name, permission_code, enabled, sort_order)
SELECT r.menu_id, t.id, coalesce(a.name, t.name), 'system:' || a.resource || ':' || t.code, true,
       coalesce(a.sort_order, t.sort_order)
FROM actions a
JOIN sys_menu_route r ON r.access_permission_code = 'system:' || a.resource || ':read'
JOIN sys_operation_type t ON t.code = a.operation;
