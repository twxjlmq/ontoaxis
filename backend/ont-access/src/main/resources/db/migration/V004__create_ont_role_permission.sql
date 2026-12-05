CREATE TABLE public.ont_role_permission (
    role_id uuid NOT NULL REFERENCES public.ont_role(id),
    permission_id uuid NOT NULL REFERENCES public.ont_permission(id),
    PRIMARY KEY (role_id, permission_id)
);

COMMENT ON TABLE public.ont_role_permission IS '业务角色与功能权限的多对多关联';

COMMENT ON COLUMN public.ont_role_permission.role_id IS '被授权的业务角色UUID主键';

COMMENT ON COLUMN public.ont_role_permission.permission_id IS '授予角色的功能权限UUID主键';
