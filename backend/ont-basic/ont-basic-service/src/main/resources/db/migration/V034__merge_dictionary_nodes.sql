-- 整棵树在一次迁移事务内转换，禁止旧版本在复制期间写入字典项。
LOCK TABLE sys_dictionary, sys_dictionary_item IN ACCESS EXCLUSIVE MODE;

ALTER TABLE sys_dictionary
    DROP CONSTRAINT sys_dictionary_code_key,
    DROP COLUMN IF EXISTS root_id,
    ADD COLUMN parent_id varchar(50) REFERENCES sys_dictionary(id),
    ADD COLUMN remark varchar(500),
    ADD CONSTRAINT sys_dictionary_parent_check CHECK (id <> parent_id),
    ADD CONSTRAINT sys_dictionary_sibling_code_key UNIQUE NULLS NOT DISTINCT (parent_id, code);

DROP INDEX sys_dictionary_order_idx;
CREATE INDEX sys_dictionary_order_idx ON sys_dictionary(parent_id, sort_order, code);
COMMENT ON TABLE sys_dictionary IS '系统字典树节点';
COMMENT ON COLUMN sys_dictionary.parent_id IS '直接上级，根字典为空';
COMMENT ON COLUMN sys_dictionary.remark IS '节点备注';

-- 从每个字典的一级选项出发，仅在原字典内解析父编码。环或孤立节点不能被静默丢弃。
DO $$
DECLARE
    copied bigint;
BEGIN
    WITH RECURSIVE nodes AS (
        SELECT id, dictionary_id, dictionary_id AS parent_id, code, name, enabled, sort_order
        FROM sys_dictionary_item WHERE parent_code IS NULL
        UNION ALL
        SELECT c.id, c.dictionary_id, p.id, c.code, c.name, c.enabled, c.sort_order
        FROM sys_dictionary_item c JOIN nodes p
          ON c.dictionary_id = p.dictionary_id AND c.parent_code = p.code
    )
    INSERT INTO sys_dictionary(id, parent_id, code, name, enabled, sort_order)
    SELECT id, parent_id, code, name, enabled, sort_order FROM nodes;

    GET DIAGNOSTICS copied = ROW_COUNT;
    IF copied <> (SELECT count(*) FROM sys_dictionary_item) THEN
        RAISE EXCEPTION '字典项存在循环或无效上级，无法完成迁移';
    END IF;
END $$;

DROP TABLE sys_dictionary_item;
DELETE FROM sys_parameter WHERE code = 'dictionary.item-limit';
