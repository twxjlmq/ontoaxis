-- 观测入口独立授权，每类资源另验读取权限。
INSERT INTO sys_permission(code,name) VALUES ('aip:observability:read','查看 AIP 可观测性')
ON CONFLICT (code) DO NOTHING;

WITH entry AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,m.parent_id,'PAGE','AIP Observability','lucide:activity',60,true
    FROM sys_menu m JOIN sys_menu_route r ON m.id=r.menu_id WHERE r.route_path='/aip/evals'
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/aip/observability','aip:observability:read' FROM entry;
