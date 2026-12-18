INSERT INTO sys_permission(code,name) VALUES
    ('object:action:read','查看动作类型'),
    ('object:action:create','创建动作类型'),
    ('object:action:update','修改动作类型'),
    ('object:action:delete','删除动作类型'),
    ('object:action:execute','执行动作'),
    ('object:action:review','审核动作')
ON CONFLICT (code) DO NOTHING;

WITH entries AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,m.parent_id,'PAGE',a.name,a.icon,a.ord,true
    FROM sys_menu m JOIN sys_menu_route r ON m.id=r.menu_id
    CROSS JOIN (VALUES ('动作类型','lucide:zap',18),('动作审核','lucide:clipboard-check',30)) AS a(name,icon,ord)
    WHERE r.route_path='/object/types'
    RETURNING id,name
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,CASE name WHEN '动作类型' THEN '/object/actions' ELSE '/automation/approvals' END,
       CASE name WHEN '动作类型' THEN 'object:action:read' ELSE 'object:action:review' END FROM entries;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code='object:action:' || t.code
WHERE r.route_path='/object/actions' AND t.code IN ('create','update','delete','execute');
