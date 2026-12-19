-- 数据加工下挂跨模块血缘入口，资源可见性仍由各业务域控制。
INSERT INTO sys_permission(code,name) VALUES ('lineage:graph:read','查看数据血缘')
ON CONFLICT (code) DO NOTHING;

WITH entry AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,m.parent_id,'PAGE','数据血缘','lucide:network',30,true
    FROM sys_menu m JOIN sys_menu_route r ON m.id=r.menu_id WHERE r.route_path='/pipeline/flows'
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/lineage','lineage:graph:read' FROM entry;
