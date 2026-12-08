-- 仅迁移相同业务能力的命名空间，权限主键及角色关联保持不变。
UPDATE public.ont_permission
SET code = 'system:role:' || substring(code from 13)
WHERE code IN ('access:role:read', 'access:role:create', 'access:role:update',
               'access:role:delete', 'access:role:authorize', 'access:role:members');

UPDATE public.ont_menu SET entry_code = 'system.roles' WHERE entry_code = 'access.roles';
