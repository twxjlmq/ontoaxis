CREATE TABLE public.ont_menu_route (
 menu_id varchar(36) PRIMARY KEY REFERENCES public.ont_menu(id) ON DELETE CASCADE,
 route_path varchar(256) NOT NULL UNIQUE,
 access_permission_code varchar(128) NOT NULL REFERENCES public.ont_permission(code)
);

COMMENT ON TABLE public.ont_menu_route IS '页面菜单路由及页面访问权限配置';

COMMENT ON COLUMN public.ont_menu_route.menu_id IS '所属菜单标识';

COMMENT ON COLUMN public.ont_menu_route.route_path IS '站内绝对路由路径，不代表后端页面注册';

COMMENT ON COLUMN public.ont_menu_route.access_permission_code IS '已注册页面读取权限编码';

-- 路由由独立表维护，保留旧入口字段但页面不再必须绑定后端固定入口。
ALTER TABLE public.ont_menu DROP CONSTRAINT ont_menu_type_entry;
ALTER TABLE public.ont_menu ADD CONSTRAINT ont_menu_type_entry CHECK (menu_type='PAGE' OR entry_code IS NULL);
