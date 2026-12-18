INSERT INTO sys_permission(code,name) VALUES
    ('automation:rule:read','查看自动化'),
    ('automation:rule:create','创建自动化'),
    ('automation:rule:update','修改自动化'),
    ('automation:rule:delete','删除自动化'),
    ('automation:rule:publish','发布自动化'),
    ('automation:rule:execute','执行自动化')
ON CONFLICT (code) DO NOTHING;

WITH application AS (
    INSERT INTO sys_menu(id,menu_type,name,icon,sort_order,enabled)
    VALUES (gen_random_uuid()::text,'APPLICATION','Automate','lucide:workflow',240,true)
    RETURNING id
), page AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,id,'PAGE','自动化','lucide:zap',10,true FROM application
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/automation/rules','automation:rule:read' FROM page;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t JOIN sys_permission p ON p.code='automation:rule:' || t.code
WHERE r.route_path='/automation/rules' AND t.code IN ('create','update','delete','publish','execute');
