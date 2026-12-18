-- 启动时按已声明且启用的功能权限同步内置管理员授权。
INSERT INTO sys_role (code, name, builtin) VALUES ('system_admin', '系统管理员', true);
INSERT INTO sys_initialization_state (id, initialized, initialization_version)
VALUES ('1', false, 1);

INSERT INTO sys_resource_lock (lock_key) VALUES ('menu:tree');
INSERT INTO sys_parameter(code) VALUES ('operation-type.limit');

INSERT INTO sys_operation_type(id,code,name,description,builtin,enabled,sort_order) VALUES
 ('19877fe0-234e-5b8c-8447-954cee10733c','read','查看','查看操作',true,true,10),
 ('2252de42-4bf8-554a-ade3-b5bb954a2d22','create','新增','新增操作',true,true,20),
 ('613ebdfa-d0ff-51dc-b350-6d72eb0c8b26','update','修改','修改操作',true,true,30),
 ('e6fa39cf-6053-539d-9f87-de65d1682d4d','delete','删除','删除操作',true,true,40),
 ('366eed3b-49ff-5fdd-8d47-aed5102be60b','export','导出','导出操作',true,true,50),
 ('6c983685-e1c3-5cc7-b0e4-eb6b5987fe7e','import','导入','导入操作',true,true,60),
 ('54c89178-c37a-559a-86ee-7ebf6cb7a489','approve','批准','批准操作',true,true,70),
 ('e9ae611b-1174-5ebb-9c7e-baa19d92bf71','reject','拒绝','拒绝操作',true,true,80),
 ('2895228d-c6a5-55d1-8f14-74fdae18ed1d','publish','发布','发布操作',true,true,90),
 ('84979c35-1169-5515-89ca-a594a51039e8','archive','归档','归档操作',true,true,100),
 ('8daf85af-f5cf-53cf-9751-d208b488aa98','execute','执行','执行操作',true,true,110),
 ('0ee23c08-0a6b-54ea-a30a-e8f99e5a91f0','retry','重试','重试操作',true,true,120),
 ('cab65b44-70dd-5b39-a67e-5148bac88982','authorize','授权','授权操作',true,true,130),
 ('f365ec93-7ddd-5b75-b13b-45023edace27','members','成员管理','成员管理操作',true,true,140);
