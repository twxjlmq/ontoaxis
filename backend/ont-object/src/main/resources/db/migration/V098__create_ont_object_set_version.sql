CREATE TABLE ont_object_set_version (
    set_id uuid NOT NULL REFERENCES ont_object_set(id),
    version bigint NOT NULL CHECK (version > 0),
    name varchar(120) NOT NULL,
    description varchar(500) NOT NULL,
    kind varchar(12) NOT NULL,
    definition jsonb NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (set_id,version),
    CHECK ((kind='DYNAMIC' AND jsonb_typeof(definition)='object') OR
           (kind='STATIC' AND jsonb_typeof(definition)='array'))
);
COMMENT ON TABLE ont_object_set_version IS '个人对象集合不可变条件或固定成员清单';
COMMENT ON COLUMN ont_object_set_version.set_id IS '集合标识';
COMMENT ON COLUMN ont_object_set_version.version IS '集合版本';
COMMENT ON COLUMN ont_object_set_version.name IS '集合名称';
COMMENT ON COLUMN ont_object_set_version.description IS '集合说明';
COMMENT ON COLUMN ont_object_set_version.kind IS 'DYNAMIC 按条件筛选，STATIC 按固定标识读取';
COMMENT ON COLUMN ont_object_set_version.definition IS '动态查询条件或固定对象标识数组，不含实例属性副本';
COMMENT ON COLUMN ont_object_set_version.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_object_set_version.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_set_version.create_time IS '创建时间';
