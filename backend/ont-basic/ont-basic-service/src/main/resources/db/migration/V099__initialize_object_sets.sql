-- 对象浏览器已有“查看同步记录”，单独登记浏览集合操作，保留原有授权。
INSERT INTO sys_permission(code,name) VALUES
    ('object:set:read','查看对象集合'),
    ('object:set:create','新建对象集合'),
    ('object:set:update','编辑对象集合'),
    ('object:set:delete','删除对象集合')
ON CONFLICT (code) DO NOTHING;

INSERT INTO sys_operation_type(code,name,description,builtin,enabled,sort_order) VALUES
    ('browse','浏览','浏览已保存的集合',true,true,170)
ON CONFLICT (code) DO NOTHING;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code='object:set:' || CASE WHEN t.code='browse' THEN 'read' ELSE t.code END
WHERE r.route_path='/object/explorer' AND t.code IN ('browse','create','update','delete');
