INSERT INTO public.ont_role (code, name, builtin) VALUES ('system_admin', '系统管理员', true);

INSERT INTO public.ont_permission (code, name) VALUES ('system:authorization:manage', '管理系统角色授权');

INSERT INTO public.ont_role_permission (role_id, permission_id)
SELECT r.id,p.id FROM public.ont_role r CROSS JOIN public.ont_permission p WHERE r.code='system_admin' AND p.code='system:authorization:manage';
