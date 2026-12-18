-- 注册和使用分别授权。系统管理的页面入口不作为调用模型的前置权限。
INSERT INTO sys_permission(code,name) VALUES
('system:llm-provider:read','查看 LLM 提供商'),
('system:llm-provider:create','注册 LLM 提供商'),
('system:llm-provider:update','修改 LLM 提供商'),
('system:llm-provider:delete','删除 LLM 提供商'),
('system:llm-provider:execute','使用已注册模型')
ON CONFLICT (code) DO NOTHING;

WITH entry AS (
    INSERT INTO sys_menu(id,parent_id,menu_type,name,icon,sort_order,enabled)
    SELECT gen_random_uuid()::text,m.parent_id,'PAGE','LLM 提供商','lucide:bot',55,true
    FROM sys_menu m JOIN sys_menu_route r ON m.id=r.menu_id WHERE r.route_path='/system/parameters'
    RETURNING id
)
INSERT INTO sys_menu_route(menu_id,route_path,access_permission_code)
SELECT id,'/system/llm-providers','system:llm-provider:read' FROM entry;

INSERT INTO sys_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT r.menu_id,t.id,p.name,p.code,true,t.sort_order
FROM sys_menu_route r CROSS JOIN sys_operation_type t
JOIN sys_permission p ON p.code='system:llm-provider:' || t.code
WHERE r.route_path='/system/llm-providers' AND t.code IN ('create','update','delete','execute');
