WITH page AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,m.parent_id,'PAGE','AIP Evals','lucide:flask-conical',40,true
    FROM sys_menu m JOIN sys_menu_route r ON m.id=r.menu_id WHERE r.route_path='/aip/chat'
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/aip/evals','aip:agent:read' FROM page;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code='aip:agent:' || t.code
WHERE r.route_path='/aip/evals' AND t.code IN ('update','execute');
