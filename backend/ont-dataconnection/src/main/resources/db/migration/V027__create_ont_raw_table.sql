CREATE TABLE ont_raw_table (
    id varchar(50) PRIMARY KEY,
    source_id varchar(50) NOT NULL REFERENCES ont_data_source(id),
    schema_name varchar(256) NOT NULL,
    table_name varchar(256) NOT NULL,
    field_count integer NOT NULL CHECK (field_count BETWEEN 1 AND 10000),
    fields jsonb NOT NULL CHECK (jsonb_typeof(fields) = 'array' AND jsonb_array_length(fields) = field_count),
    fingerprint varchar(64) NOT NULL CONSTRAINT ont_raw_table_fingerprint_format CHECK (fingerprint ~ '^[0-9a-f]{64}$'),
    synced_at timestamptz NOT NULL,
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    updater_id varchar(50),
    updater varchar(255),
    update_time timestamp,
    version bigint NOT NULL,
    UNIQUE (source_id, schema_name, table_name)
);
CREATE INDEX ont_raw_table_source_time ON ont_raw_table(source_id, synced_at DESC, id DESC);
COMMENT ON TABLE ont_raw_table IS '按数据源登记的原始表结构，不存储源库行数据';
COMMENT ON COLUMN ont_raw_table.id IS '原始表标识';
COMMENT ON COLUMN ont_raw_table.source_id IS '归属数据源';
COMMENT ON COLUMN ont_raw_table.schema_name IS '库或模式名';
COMMENT ON COLUMN ont_raw_table.table_name IS '源表名';
COMMENT ON COLUMN ont_raw_table.field_count IS '字段数量';
COMMENT ON COLUMN ont_raw_table.fields IS '按源库顺序保存的字段名称和类型';
COMMENT ON COLUMN ont_raw_table.synced_at IS '最近一次成功拉取时间';
COMMENT ON COLUMN ont_raw_table.version IS '结构版本';
COMMENT ON COLUMN ont_raw_table.fingerprint IS '按字段顺序计算名称和类型的 SHA-256 结构指纹，64 位小写十六进制';
COMMENT ON COLUMN ont_raw_table.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_raw_table.creator IS '创建人';
COMMENT ON COLUMN ont_raw_table.create_time IS '创建时间';
COMMENT ON COLUMN ont_raw_table.updater_id IS '修改人标识';
COMMENT ON COLUMN ont_raw_table.updater IS '修改人';
COMMENT ON COLUMN ont_raw_table.update_time IS '最近修改时间';
