-- 新页面与操作仅注册元数据，既有角色按需授权。
INSERT INTO sys_permission(code, name) VALUES
    ('object:type:read', '查看对象类型'),
    ('object:type:create', '创建对象类型'),
    ('object:type:update', '修改对象类型'),
    ('object:type:execute', '预览对象映射'),
    ('object:type:delete', '删除对象类型')
ON CONFLICT (code) DO NOTHING;

WITH application AS (
    INSERT INTO sys_menu(id,menu_type,name,icon,sort_order,enabled)
    VALUES (gen_random_uuid()::text,'APPLICATION','本体管理','lucide:network',220,true)
    RETURNING id
), page AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,id,'PAGE','对象类型','lucide:boxes',10,true FROM application
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/object/types','object:type:read' FROM page;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r JOIN sys_operation_type t ON t.code <> 'read'
JOIN sys_permission p ON p.code = 'object:type:' || t.code
WHERE r.route_path = '/object/types';
