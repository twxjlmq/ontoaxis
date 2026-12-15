CREATE TABLE sys_dictionary_release (
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    creator_id varchar(50),
    creator varchar(25),
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    dictionary_id varchar(50) NOT NULL REFERENCES sys_dictionary(id),
    revision integer NOT NULL CHECK (revision > 0),
    snapshot jsonb NOT NULL CHECK (jsonb_typeof(snapshot) = 'object'),
    UNIQUE (dictionary_id, revision)
);

COMMENT ON TABLE sys_dictionary_release IS '不可变计算字典版本';
COMMENT ON COLUMN sys_dictionary_release.id IS '稳定记录标识';
COMMENT ON COLUMN sys_dictionary_release.create_time IS '创建时间';
COMMENT ON COLUMN sys_dictionary_release.creator_id IS '创建人标识';
COMMENT ON COLUMN sys_dictionary_release.creator IS '创建人名称';
COMMENT ON COLUMN sys_dictionary_release.update_time IS '最后修改时间';
COMMENT ON COLUMN sys_dictionary_release.updater_id IS '修改人标识';
COMMENT ON COLUMN sys_dictionary_release.updater IS '修改人名称';
COMMENT ON COLUMN sys_dictionary_release.dictionary_id IS '来源字典标识';
COMMENT ON COLUMN sys_dictionary_release.revision IS '发布时的字典版本';
COMMENT ON COLUMN sys_dictionary_release.snapshot IS '发布时的类型和全部选项快照';
