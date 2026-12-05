INSERT INTO public.ont_initialization_state (id, initialized, initialization_version)
VALUES (1, false, 1);

INSERT INTO public.ont_menu_write_lock VALUES (1);

INSERT INTO public.ont_menu VALUES
 ('system',NULL,'DIRECTORY','系统管理','Setting',100,true,NULL,0),
 ('access-roles','system','ENTRY','角色授权','User',10,true,'access.roles',0),
 ('system-menus','system','ENTRY','菜单管理','Setting',20,true,'system.menus',0);
