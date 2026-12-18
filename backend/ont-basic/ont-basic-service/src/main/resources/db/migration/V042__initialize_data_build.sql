-- 默认应用入口和操作绑定，不向已有角色追加权限。
INSERT INTO sys_permission(code, name) VALUES
    ('pipeline:flow:read', '查看数据管道'),
    ('pipeline:flow:create', '创建数据管道'),
    ('pipeline:flow:update', '修改数据管道'),
    ('pipeline:flow:delete', '删除数据管道'),
    ('pipeline:flow:execute', '预览数据管道'),
    ('pipeline:flow:publish', '部署管道'),
    ('dataset:definition:read', '查看数据集'),
    ('dataset:definition:create', '创建输出数据集'),
    ('dataset:definition:publish', '编辑数据集元数据'),
    ('dataset:definition:execute', '查询数据集'),
    ('dataset:definition:export', '导出数据集'),
    ('dataset:definition:delete', '删除数据集')
ON CONFLICT (code) DO NOTHING;

WITH application AS (
    INSERT INTO sys_menu(id,menu_type,name,icon,sort_order,enabled)
    VALUES (gen_random_uuid()::text,'APPLICATION','数据加工','lucide:workflow',210,true)
    RETURNING id
), pages(id,name,icon,sort_order,route_path,permission_code) AS (
    VALUES (gen_random_uuid()::text,'Pipeline Builder','lucide:workflow',10,'/pipeline/flows','pipeline:flow:read'),
           (gen_random_uuid()::text,'数据集','lucide:layers',20,'/dataset/definitions','dataset:definition:read')
), inserted AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT p.id, a.id,'PAGE',p.name,p.icon,p.sort_order,true
    FROM application a CROSS JOIN pages p
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT i.id,p.route_path,p.permission_code FROM inserted i JOIN pages p USING(id);

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r JOIN sys_operation_type t ON t.code <> 'read'
JOIN sys_permission p ON p.code = regexp_replace(r.access_permission_code, ':read$', ':' || t.code)
WHERE r.route_path IN ('/pipeline/flows','/dataset/definitions');
