-- 沿用对象类型所属的本体管理菜单，仅登记功能，不改变已有角色授权。
INSERT INTO sys_permission(code,name) VALUES
    ('object:instance:read','查看对象实例'),
    ('object:sync:read','查看对象同步记录'),
    ('object:sync:execute','执行对象同步')
ON CONFLICT (code) DO NOTHING;

WITH entry AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,m.parent_id,'PAGE','对象浏览器','lucide:search',20,true
    FROM sys_menu m JOIN sys_menu_route r ON m.id=r.menu_id WHERE r.route_path='/object/types'
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/object/explorer','object:instance:read' FROM entry;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code='object:sync:' || t.code
WHERE r.route_path='/object/explorer' AND t.code IN ('read','execute');
