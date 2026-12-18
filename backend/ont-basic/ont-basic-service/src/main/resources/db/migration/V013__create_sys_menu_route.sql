CREATE TABLE sys_menu_route (
    menu_id varchar(50) PRIMARY KEY REFERENCES sys_menu(id) ON DELETE CASCADE,
    route_path varchar(256) NOT NULL UNIQUE,
    access_permission_code varchar(128) NOT NULL REFERENCES sys_permission(code)
);

COMMENT ON TABLE sys_menu_route IS '页面菜单路由及页面访问权限配置';
COMMENT ON COLUMN sys_menu_route.menu_id IS '所属菜单标识';
COMMENT ON COLUMN sys_menu_route.route_path IS '站内绝对路由路径，不代表后端页面注册';
COMMENT ON COLUMN sys_menu_route.access_permission_code IS '已注册页面读取权限编码';
