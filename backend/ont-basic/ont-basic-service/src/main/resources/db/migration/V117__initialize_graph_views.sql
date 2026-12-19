-- 查看视图沿用原有查看关系图权限。操作类型与同一菜单中的关联类型增删分开。
INSERT INTO sys_permission(code,name) VALUES
    ('object:graph:create','保存分析视图'),
    ('object:graph:delete','删除分析视图')
ON CONFLICT (code) DO NOTHING;

INSERT INTO sys_operation_type(code,name,description,builtin,enabled,sort_order) VALUES
    ('save_view','保存视图','保存当前查询和展示方式',true,true,180),
    ('delete_view','删除视图','删除本人保存的视图',true,true,190)
ON CONFLICT (code) DO NOTHING;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code=CASE t.code
    WHEN 'save_view' THEN 'object:graph:create'
    WHEN 'delete_view' THEN 'object:graph:delete' END
WHERE r.route_path='/object/links' AND t.code IN ('save_view','delete_view');
