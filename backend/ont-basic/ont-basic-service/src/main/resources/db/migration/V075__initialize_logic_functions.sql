INSERT INTO sys_permission(code,name) VALUES
    ('logic:function:read','查看函数'),
    ('logic:function:create','创建函数'),
    ('logic:function:update','修改函数'),
    ('logic:function:delete','删除函数'),
    ('logic:function:publish','发布函数'),
    ('logic:function:execute','执行函数')
ON CONFLICT (code) DO NOTHING;

WITH application AS (
    INSERT INTO sys_menu(id,menu_type,name,icon,sort_order,enabled)
    VALUES (gen_random_uuid()::text,'APPLICATION','Logic','lucide:square-function',230,true)
    RETURNING id
), page AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,id,'PAGE','函数','lucide:calculator',10,true FROM application
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/logic/functions','logic:function:read' FROM page;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t JOIN sys_permission p ON p.code='logic:function:' || t.code
WHERE r.route_path='/logic/functions' AND t.code IN ('create','update','delete','publish','execute');
