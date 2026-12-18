INSERT INTO sys_permission(code,name) VALUES
    ('workshop:app:read','查看应用'),
    ('workshop:app:create','新建应用'),
    ('workshop:app:update','修改应用'),
    ('workshop:app:delete','删除应用'),
    ('workshop:app:publish','发布应用'),
    ('workshop:app:run','运行应用')
ON CONFLICT (code) DO NOTHING;

WITH application AS (
    INSERT INTO sys_menu(id,menu_type,name,icon,sort_order,enabled)
    VALUES (gen_random_uuid()::text,'APPLICATION','Workshop','lucide:panels-top-left',250,true)
    RETURNING id
), page AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,id,'PAGE','业务应用','lucide:panels-top-left',10,true FROM application
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/workshop/apps','workshop:app:read' FROM page;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code='workshop:app:' || CASE t.code WHEN 'execute' THEN 'run' ELSE t.code END
WHERE r.route_path='/workshop/apps' AND t.code IN ('create','update','delete','publish','execute');
