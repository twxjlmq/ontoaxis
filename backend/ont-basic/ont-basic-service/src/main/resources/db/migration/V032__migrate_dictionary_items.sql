INSERT INTO sys_dictionary_item(id, dictionary_id, code, name, enabled, sort_order)
SELECT item->>'id', d.id, item->>'code', item->>'name', (item->>'enabled')::boolean, (item->>'sortOrder')::integer
FROM sys_dictionary d CROSS JOIN LATERAL jsonb_array_elements(d.items) item;

ALTER TABLE sys_dictionary DROP COLUMN items, DROP COLUMN published_version;
COMMENT ON TABLE sys_dictionary IS '系统字典';
-- 历史快照离线保留，解除对当前字典删除的约束。
ALTER TABLE sys_dictionary_release DROP CONSTRAINT sys_dictionary_release_dictionary_id_fkey;
ALTER TABLE sys_dictionary_release RENAME TO sys_dictionary_release_archive;
DELETE FROM sys_menu_operation WHERE permission_code = 'system:dictionary:publish';
DELETE FROM sys_role_permission WHERE permission_id IN (SELECT id FROM sys_permission WHERE code = 'system:dictionary:publish');
DELETE FROM sys_permission WHERE code = 'system:dictionary:publish'
    AND NOT EXISTS (SELECT 1 FROM sys_menu_route WHERE access_permission_code = 'system:dictionary:publish');
