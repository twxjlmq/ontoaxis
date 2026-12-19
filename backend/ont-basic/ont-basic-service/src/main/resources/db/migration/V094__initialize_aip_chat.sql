INSERT INTO sys_permission(code,name) VALUES
    ('aip:chat:read','查看会话'),
    ('aip:chat:create','新建会话'),
    ('aip:chat:delete','删除会话'),
    ('aip:chat:execute','执行问答')
ON CONFLICT (code) DO NOTHING;

WITH application AS (
    INSERT INTO sys_menu(id,menu_type,name,icon,sort_order,enabled)
    VALUES (gen_random_uuid()::text,'APPLICATION','AIP','lucide:messages-square',270,true)
    RETURNING id
), page AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,id,'PAGE','智能助手','lucide:messages-square',10,true FROM application
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/aip/chat','aip:chat:read' FROM page;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code='aip:chat:' || t.code
WHERE r.route_path='/aip/chat' AND t.code IN ('create','delete','execute');
