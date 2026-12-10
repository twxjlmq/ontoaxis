INSERT INTO sys_initialization_state (id, initialized, initialization_version)
VALUES ('1', false, 1);

INSERT INTO sys_resource_lock (lock_key) VALUES ('menu:tree');

INSERT INTO sys_menu (id,parent_id,menu_type,name,icon,sort_order,enabled,entry_code,version) VALUES
 ('system',NULL,'APPLICATION','系统管理','Setting',100,true,NULL,0),
 ('access-roles','system','PAGE','角色授权','User',10,true,'access.roles',0),
 ('system-menus','system','PAGE','菜单管理','Setting',20,true,'system.menus',0);
