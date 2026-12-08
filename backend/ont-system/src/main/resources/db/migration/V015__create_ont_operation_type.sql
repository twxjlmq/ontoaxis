CREATE TABLE public.ont_operation_type (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 code varchar(64) NOT NULL UNIQUE,
 name varchar(80) NOT NULL,
 description varchar(500) NOT NULL DEFAULT '',
 builtin boolean NOT NULL DEFAULT false,
 enabled boolean NOT NULL DEFAULT true,
 sort_order integer NOT NULL DEFAULT 0,
 version integer NOT NULL DEFAULT 0 CHECK (version >= 0)
);

COMMENT ON TABLE public.ont_operation_type IS '统一操作类型语义目录，停用仅阻止新增菜单引用';

COMMENT ON COLUMN public.ont_operation_type.id IS '操作类型稳定标识';

COMMENT ON COLUMN public.ont_operation_type.code IS '不可变稳定语义编码';

COMMENT ON COLUMN public.ont_operation_type.name IS '操作类型展示名称';

COMMENT ON COLUMN public.ont_operation_type.description IS '操作语义说明';

COMMENT ON COLUMN public.ont_operation_type.builtin IS '是否系统内置，内置不可删除';

COMMENT ON COLUMN public.ont_operation_type.enabled IS '是否允许新增引用，停用不改变已有绑定';

COMMENT ON COLUMN public.ont_operation_type.sort_order IS '稳定列表排序值';

COMMENT ON COLUMN public.ont_operation_type.version IS '乐观锁版本';
