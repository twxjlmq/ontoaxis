CREATE TABLE sys_dictionary (
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    creator_id varchar(50),
    creator varchar(25),
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    parent_id varchar(50) REFERENCES sys_dictionary(id),
    code varchar(64) NOT NULL,
    name varchar(80) NOT NULL,
    enabled boolean NOT NULL,
    sort_order integer NOT NULL CHECK (sort_order BETWEEN 0 AND 100000),
    remark varchar(500),
    CONSTRAINT sys_dictionary_parent_check CHECK (id <> parent_id),
    CONSTRAINT sys_dictionary_sibling_code_key UNIQUE NULLS NOT DISTINCT (parent_id, code)
);

CREATE INDEX sys_dictionary_order_idx ON sys_dictionary(parent_id, sort_order, code);

COMMENT ON TABLE sys_dictionary IS '系统字典树节点';
COMMENT ON COLUMN sys_dictionary.id IS '稳定记录标识';
COMMENT ON COLUMN sys_dictionary.create_time IS '创建时间';
COMMENT ON COLUMN sys_dictionary.creator_id IS '创建人标识';
COMMENT ON COLUMN sys_dictionary.creator IS '创建人名称';
COMMENT ON COLUMN sys_dictionary.update_time IS '最后修改时间';
COMMENT ON COLUMN sys_dictionary.updater_id IS '修改人标识';
COMMENT ON COLUMN sys_dictionary.updater IS '修改人名称';
COMMENT ON COLUMN sys_dictionary.code IS '稳定字典编码';
COMMENT ON COLUMN sys_dictionary.name IS '字典名称';
COMMENT ON COLUMN sys_dictionary.enabled IS '是否开放新选择';
COMMENT ON COLUMN sys_dictionary.sort_order IS '显示顺序';
COMMENT ON COLUMN sys_dictionary.parent_id IS '直接上级，根字典为空';
COMMENT ON COLUMN sys_dictionary.remark IS '节点备注';
