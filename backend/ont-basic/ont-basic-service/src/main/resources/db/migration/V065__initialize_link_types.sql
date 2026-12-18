-- 新页面沿用对象类型的父菜单。关联操作和投影重建各自授权。
INSERT INTO sys_permission(code,name) VALUES
    ('object:link:read','查看关联类型'),
    ('object:link:create','创建关联类型'),
    ('object:link:update','修改关联类型'),
    ('object:link:delete','删除关联类型'),
    ('object:link:execute','同步关联实例'),
    ('object:link:unlink','解除关联'),
    ('object:graph:read','查看关系图'),
    ('object:graph:execute','重建图投影')
ON CONFLICT (code) DO NOTHING;

INSERT INTO sys_operation_type(code,name,description,builtin,enabled,sort_order) VALUES
    ('unlink','解除关联','结束指定关联的有效期',true,true,150),
    ('rebuild','重建','重新生成查询投影',true,true,160)
ON CONFLICT (code) DO NOTHING;

WITH entry AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,m.parent_id,'PAGE','关联类型','lucide:link',15,true
    FROM sys_menu m JOIN sys_menu_route r ON m.id=r.menu_id WHERE r.route_path='/object/types'
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/object/links','object:link:read' FROM entry;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code=CASE t.code
    WHEN 'read' THEN 'object:graph:read'
    WHEN 'rebuild' THEN 'object:graph:execute'
    ELSE 'object:link:' || t.code END
WHERE r.route_path='/object/links' AND t.code IN ('read','create','update','delete','execute','unlink','rebuild');
