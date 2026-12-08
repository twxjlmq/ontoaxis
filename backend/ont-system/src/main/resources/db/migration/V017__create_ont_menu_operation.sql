CREATE TABLE public.ont_menu_operation (
 menu_id varchar(36) NOT NULL REFERENCES public.ont_menu(id) ON DELETE CASCADE,
 operation_type_id uuid NOT NULL REFERENCES public.ont_operation_type(id),
 name varchar(80) NOT NULL,
 permission_code varchar(128) NOT NULL REFERENCES public.ont_permission(code),
 enabled boolean NOT NULL,
 sort_order integer NOT NULL,
 PRIMARY KEY (menu_id, operation_type_id)
);

COMMENT ON TABLE public.ont_menu_operation IS '菜单操作与统一类型及实际权限的关联';

COMMENT ON COLUMN public.ont_menu_operation.menu_id IS '所属菜单标识';

COMMENT ON COLUMN public.ont_menu_operation.operation_type_id IS '关联操作类型，引用时禁止删除';

COMMENT ON COLUMN public.ont_menu_operation.name IS '当前菜单中的操作展示名称';

COMMENT ON COLUMN public.ont_menu_operation.permission_code IS '已实现后端功能权限编码';

COMMENT ON COLUMN public.ont_menu_operation.enabled IS '当前菜单操作是否启用，不改变权限本身';

COMMENT ON COLUMN public.ont_menu_operation.sort_order IS '同级操作排序值';

CREATE INDEX ont_menu_operation_type_idx ON public.ont_menu_operation(operation_type_id);
