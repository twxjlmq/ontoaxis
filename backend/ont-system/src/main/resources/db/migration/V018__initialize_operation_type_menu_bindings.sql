-- 初始语义目录与系统页面绑定；不修改已有角色的授权关联。
INSERT INTO public.ont_operation_type(id,code,name,description,builtin,enabled,sort_order,version) VALUES
 ('19877fe0-234e-5b8c-8447-954cee10733c','read','查看','查看操作',true,true,10,0),
 ('2252de42-4bf8-554a-ade3-b5bb954a2d22','create','新增','新增操作',true,true,20,0),
 ('613ebdfa-d0ff-51dc-b350-6d72eb0c8b26','update','修改','修改操作',true,true,30,0),
 ('e6fa39cf-6053-539d-9f87-de65d1682d4d','delete','删除','删除操作',true,true,40,0),
 ('366eed3b-49ff-5fdd-8d47-aed5102be60b','export','导出','导出操作',true,true,50,0),
 ('6c983685-e1c3-5cc7-b0e4-eb6b5987fe7e','import','导入','导入操作',true,true,60,0),
 ('54c89178-c37a-559a-86ee-7ebf6cb7a489','approve','批准','批准操作',true,true,70,0),
 ('e9ae611b-1174-5ebb-9c7e-baa19d92bf71','reject','拒绝','拒绝操作',true,true,80,0),
 ('2895228d-c6a5-55d1-8f14-74fdae18ed1d','publish','发布','发布操作',true,true,90,0),
 ('84979c35-1169-5515-89ca-a594a51039e8','archive','归档','归档操作',true,true,100,0),
 ('8daf85af-f5cf-53cf-9751-d208b488aa98','execute','执行','执行操作',true,true,110,0),
 ('0ee23c08-0a6b-54ea-a30a-e8f99e5a91f0','retry','重试','重试操作',true,true,120,0),
 ('cab65b44-70dd-5b39-a67e-5148bac88982','authorize','授权','授权操作',true,true,130,0),
 ('f365ec93-7ddd-5b75-b13b-45023edace27','members','成员管理','成员管理操作',true,true,140,0);

INSERT INTO public.ont_permission(code,name) SELECT 'system:role:read','查看角色' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:role:read');
INSERT INTO public.ont_permission(code,name) SELECT 'system:role:create','新增角色' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:role:create');
INSERT INTO public.ont_permission(code,name) SELECT 'system:role:update','修改角色' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:role:update');
INSERT INTO public.ont_permission(code,name) SELECT 'system:role:delete','删除角色' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:role:delete');
INSERT INTO public.ont_permission(code,name) SELECT 'system:role:authorize','配置授权角色' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:role:authorize');
INSERT INTO public.ont_permission(code,name) SELECT 'system:role:members','管理成员角色' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:role:members');
INSERT INTO public.ont_permission(code,name) SELECT 'system:menu:read','查看菜单' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:menu:read');
INSERT INTO public.ont_permission(code,name) SELECT 'system:menu:create','新增菜单' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:menu:create');
INSERT INTO public.ont_permission(code,name) SELECT 'system:menu:update','修改菜单' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:menu:update');
INSERT INTO public.ont_permission(code,name) SELECT 'system:menu:delete','删除菜单' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:menu:delete');
INSERT INTO public.ont_permission(code,name) SELECT 'system:operation-type:read','查看操作类型' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:operation-type:read');
INSERT INTO public.ont_permission(code,name) SELECT 'system:operation-type:create','新增操作类型' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:operation-type:create');
INSERT INTO public.ont_permission(code,name) SELECT 'system:operation-type:update','修改操作类型' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:operation-type:update');
INSERT INTO public.ont_permission(code,name) SELECT 'system:operation-type:delete','删除操作类型' WHERE NOT EXISTS (SELECT 1 FROM public.ont_permission WHERE code='system:operation-type:delete');

-- 原系统目录可能已被删除，只有没有合法根目录时才补建独立根。
INSERT INTO public.ont_menu(id,parent_id,menu_type,name,icon,sort_order,enabled,entry_code,version)
SELECT '76d55b14-bcac-531e-9713-30c3c2ecdbdf',NULL,'APPLICATION','系统管理','Setting',100,true,NULL,0
WHERE NOT EXISTS (SELECT 1 FROM public.ont_menu WHERE menu_type='APPLICATION' AND parent_id IS NULL);

INSERT INTO public.ont_menu(id,parent_id,menu_type,name,icon,sort_order,enabled,entry_code,version)
SELECT 'system-operation-types',id,'PAGE','操作类型','Setting',30,true,'system.operation-types',0
FROM public.ont_menu WHERE menu_type='APPLICATION' AND parent_id IS NULL
AND NOT EXISTS (SELECT 1 FROM public.ont_menu WHERE id='system-operation-types')
ORDER BY enabled DESC,CASE WHEN id='system' THEN 0 ELSE 1 END,sort_order,id LIMIT 1;

-- 同一旧入口的多个菜单只映射一个真实路由；其它记录完整保留供管理者明确重配。
INSERT INTO public.ont_menu_route(menu_id,route_path,access_permission_code)
SELECT id,route_path,access_permission_code FROM (
 SELECT id,
 CASE WHEN entry_code IN ('access.roles','system.roles') THEN '/system/roles'
      WHEN entry_code='system.menus' THEN '/system/menus' ELSE '/system/operation-types' END AS route_path,
 CASE WHEN entry_code IN ('access.roles','system.roles') THEN 'system:role:read'
      WHEN entry_code='system.menus' THEN 'system:menu:read' ELSE 'system:operation-type:read' END AS access_permission_code,
 ROW_NUMBER() OVER (PARTITION BY CASE WHEN entry_code IN ('access.roles','system.roles') THEN 'roles' ELSE entry_code END
 ORDER BY enabled DESC,CASE WHEN id IN ('access-roles','system-menus','system-operation-types') THEN 0 ELSE 1 END,sort_order,id) AS owner_order
 FROM public.ont_menu WHERE menu_type='PAGE' AND entry_code IN ('access.roles','system.roles','system.menus','system.operation-types')
) candidates WHERE owner_order=1;

-- 操作绑定跟随实际路由所有者，不假设旧默认菜单标识仍存在。
INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'新增','system:role:create',true,10 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/roles' AND type.code='create';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'修改','system:role:update',true,20 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/roles' AND type.code='update';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'删除','system:role:delete',true,30 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/roles' AND type.code='delete';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'授权','system:role:authorize',true,40 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/roles' AND type.code='authorize';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'成员管理','system:role:members',true,50 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/roles' AND type.code='members';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'新增','system:menu:create',true,10 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/menus' AND type.code='create';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'修改','system:menu:update',true,20 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/menus' AND type.code='update';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'删除','system:menu:delete',true,30 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/menus' AND type.code='delete';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'新增','system:operation-type:create',true,10 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/operation-types' AND type.code='create';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'修改','system:operation-type:update',true,20 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/operation-types' AND type.code='update';

INSERT INTO public.ont_menu_operation(menu_id,operation_type_id,name,permission_code,enabled,sort_order)
SELECT route.menu_id,type.id,'删除','system:operation-type:delete',true,30 FROM public.ont_menu_route route CROSS JOIN public.ont_operation_type type WHERE route.route_path='/system/operation-types' AND type.code='delete';
