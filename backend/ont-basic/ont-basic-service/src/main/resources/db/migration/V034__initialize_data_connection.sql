INSERT INTO sys_resource_lock(lock_key) VALUES ('file:quota');

INSERT INTO sys_permission(code, name) VALUES
    ('dataconnection:file:read', '查看接入文件'),
    ('dataconnection:file:create', '上传接入文件'),
    ('dataconnection:file:export', '下载接入文件'),
    ('dataconnection:file:update', '重命名或移动文件及目录'),
    ('dataconnection:file:delete', '删除接入文件'),
    ('dataconnection:data-source:read', '查看数据源'),
    ('dataconnection:data-source:create', '新增数据源'),
    ('dataconnection:data-source:update', '修改或启停数据源'),
    ('dataconnection:data-source:delete', '删除接口或原始表登记'),
    ('dataconnection:data-source:execute', '预览与同步来源数据')
ON CONFLICT (code) DO NOTHING;

WITH application AS (
    INSERT INTO sys_menu(id, menu_type, name, icon, sort_order, enabled)
    VALUES (gen_random_uuid()::text, 'APPLICATION', '数据接入', 'lucide:cable', 200, true)
    RETURNING id
), pages(id, name, icon, sort_order, route_path, permission_code) AS (
    VALUES (gen_random_uuid()::text, '文件管理', 'lucide:folder-open', 120, '/dataconnection/files', 'dataconnection:file:read'),
           (gen_random_uuid()::text, '数据源管理', 'lucide:database', 130, '/dataconnection/data-sources', 'dataconnection:data-source:read'),
           (gen_random_uuid()::text, '原始表管理', 'lucide:table-2', 140, '/dataconnection/raw-tables', 'dataconnection:data-source:read')
), inserted AS (
    INSERT INTO sys_menu(id, parent_id, menu_type, name, icon, sort_order, enabled)
    SELECT p.id, a.id, 'PAGE', p.name, p.icon, p.sort_order, true
    FROM application a CROSS JOIN pages p
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id, route_path, access_permission_code)
SELECT i.id, p.route_path, p.permission_code FROM inserted i JOIN pages p USING(id);

-- 原始表管理复用数据源权限，只展示结构维护、预览和删除操作。
WITH actions(page, action, name) AS (
    VALUES ('files', 'create', '上传文件或新建目录'),
           ('files', 'export', '下载接入文件'),
           ('files', 'update', '重命名或移动文件及目录'),
           ('files', 'delete', '删除文件或空目录'),
           ('data-sources', 'create', '新增数据源'),
           ('data-sources', 'update', '修改或启停数据源'),
           ('data-sources', 'delete', '删除接口或原始表登记'),
           ('data-sources', 'execute', '预览与同步来源数据'),
           ('raw-tables', 'update', '拉取及同步结构'),
           ('raw-tables', 'execute', '预览源表数据'),
           ('raw-tables', 'delete', '删除原始表登记')
)
INSERT INTO sys_menu_operation(menu_id, operation_type_id, name, permission_code, enabled, sort_order)
SELECT r.menu_id, t.id, a.name, regexp_replace(r.access_permission_code, ':read$', ':' || t.code), true, t.sort_order
FROM actions a
JOIN sys_menu_route r ON r.route_path = '/dataconnection/' || a.page
JOIN sys_operation_type t ON t.code = a.action;
