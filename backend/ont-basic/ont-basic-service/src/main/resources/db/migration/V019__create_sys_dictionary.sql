CREATE TABLE sys_dictionary (
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    creator_id varchar(50),
    creator varchar(25),
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    code varchar(64) NOT NULL UNIQUE,
    name varchar(80) NOT NULL,
    enabled boolean NOT NULL,
    sort_order integer NOT NULL CHECK (sort_order BETWEEN 0 AND 100000),
    items jsonb NOT NULL CHECK (jsonb_typeof(items) = 'array' AND jsonb_array_length(items) <= 200),
    published_version integer NOT NULL DEFAULT 0 CHECK (published_version BETWEEN 0 AND version),
    version integer NOT NULL DEFAULT 0 CHECK (version >= 0)
);

CREATE INDEX sys_dictionary_order_idx ON sys_dictionary(sort_order, code);

COMMENT ON TABLE sys_dictionary IS '系统字典当前定义，选项和类型共用乐观版本';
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
COMMENT ON COLUMN sys_dictionary.items IS '同一版本的有限字典项';
COMMENT ON COLUMN sys_dictionary.published_version IS '最近发布的版本，未发布为零';
COMMENT ON COLUMN sys_dictionary.version IS '字典乐观锁版本';
