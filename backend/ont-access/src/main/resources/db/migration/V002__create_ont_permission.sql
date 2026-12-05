CREATE TABLE public.ont_permission (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code varchar(128) NOT NULL UNIQUE,
    name varchar(128) NOT NULL,
    enabled boolean NOT NULL DEFAULT true
);

COMMENT ON TABLE public.ont_permission IS '本枢功能权限定义，不替代对象、字段、动作和数据范围校验';

COMMENT ON COLUMN public.ont_permission.code IS '稳定功能权限编码，如 system:authorization:manage';

COMMENT ON COLUMN public.ont_permission.name IS '权限中文显示名称';

COMMENT ON COLUMN public.ont_permission.enabled IS '权限是否启用，停用后关联角色不再提供该权限';

COMMENT ON COLUMN public.ont_permission.id IS '独立权限唯一标识，关联通过此标识引用';
