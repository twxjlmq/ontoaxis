CREATE TABLE sys_dictionary_item (
    id varchar(50) PRIMARY KEY,
    dictionary_id varchar(50) NOT NULL REFERENCES sys_dictionary(id) ON DELETE CASCADE,
    code varchar(64) NOT NULL,
    parent_code varchar(64),
    name varchar(80) NOT NULL,
    enabled boolean NOT NULL,
    sort_order integer NOT NULL CHECK (sort_order BETWEEN 0 AND 100000),
    UNIQUE (dictionary_id, code),
    CHECK (parent_code <> code),
    FOREIGN KEY (dictionary_id, parent_code) REFERENCES sys_dictionary_item(dictionary_id, code)
        DEFERRABLE INITIALLY DEFERRED
);
COMMENT ON TABLE sys_dictionary_item IS '字典项，按所属字典和上级编码形成树';
COMMENT ON COLUMN sys_dictionary_item.id IS '稳定字典项标识';
COMMENT ON COLUMN sys_dictionary_item.dictionary_id IS '所属字典';
COMMENT ON COLUMN sys_dictionary_item.code IS '字典内唯一编码';
COMMENT ON COLUMN sys_dictionary_item.parent_code IS '上级编码，空值为一级选项';
COMMENT ON COLUMN sys_dictionary_item.name IS '字典项名称';
COMMENT ON COLUMN sys_dictionary_item.enabled IS '是否启用';
COMMENT ON COLUMN sys_dictionary_item.sort_order IS '同级排序';
