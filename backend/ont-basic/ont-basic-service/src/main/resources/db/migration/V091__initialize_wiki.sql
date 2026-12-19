INSERT INTO sys_permission(code,name) VALUES
    ('wiki:article:read','查看知识'),
    ('wiki:article:create','新建知识'),
    ('wiki:article:update','编辑知识'),
    ('wiki:article:delete','删除知识'),
    ('wiki:article:publish','发布知识'),
    ('wiki:article:review','审核知识')
ON CONFLICT (code) DO NOTHING;

WITH application AS (
    INSERT INTO sys_menu(id,menu_type,name,icon,sort_order,enabled)
    VALUES (gen_random_uuid()::text,'APPLICATION','LLM Wiki','lucide:book-open',260,true)
    RETURNING id
), page AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,id,'PAGE','知识库','lucide:book-open',10,true FROM application
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/wiki/articles','wiki:article:read' FROM page;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code='wiki:article:' || CASE t.code WHEN 'approve' THEN 'review' ELSE t.code END
WHERE r.route_path='/wiki/articles' AND t.code IN ('create','update','delete','publish','approve');
