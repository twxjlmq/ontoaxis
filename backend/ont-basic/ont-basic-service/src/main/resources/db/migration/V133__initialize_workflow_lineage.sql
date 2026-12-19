-- 工作流和数据血缘共用资源依赖查看权，不授予源资源的操作权限。
WITH entry AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,m.parent_id,'PAGE','工作流血缘','lucide:git-fork',40,true
    FROM sys_menu m JOIN sys_menu_route r ON m.id=r.menu_id WHERE r.route_path='/lineage'
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/workflow-lineage','lineage:graph:read' FROM entry;
