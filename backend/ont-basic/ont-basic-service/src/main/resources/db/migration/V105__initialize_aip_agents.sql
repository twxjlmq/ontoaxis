INSERT INTO sys_permission(code,name) VALUES
    ('aip:agent:read','查看助手'),
    ('aip:agent:create','新建助手'),
    ('aip:agent:update','编辑助手'),
    ('aip:agent:delete','删除助手'),
    ('aip:agent:publish','发布助手'),
    ('aip:agent:execute','运行助手')
ON CONFLICT (code) DO NOTHING;

WITH page AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,m.parent_id,'PAGE','Chatbot Studio','lucide:bot',20,true
    FROM sys_menu m JOIN sys_menu_route r ON m.id=r.menu_id WHERE r.route_path='/aip/chat'
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/aip/agents','aip:agent:read' FROM page;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code='aip:agent:' || t.code
WHERE r.route_path='/aip/agents' AND t.code IN ('create','update','delete','publish','execute');
