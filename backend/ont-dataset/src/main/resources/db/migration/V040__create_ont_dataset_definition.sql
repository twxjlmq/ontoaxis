CREATE TABLE ont_dataset_definition (
    manifest_id uuid NOT NULL REFERENCES ont_dataset_manifest(id),
    revision bigint NOT NULL CHECK (revision>0),
    definition jsonb NOT NULL,
    published_at timestamptz NOT NULL DEFAULT now(),
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz GENERATED ALWAYS AS (published_at) STORED,
    PRIMARY KEY (manifest_id,revision)
);
ALTER TABLE ont_dataset_manifest ADD CONSTRAINT fk_dataset_current FOREIGN KEY (id,current_version) REFERENCES ont_dataset_definition(manifest_id,revision) DEFERRABLE INITIALLY DEFERRED;
COMMENT ON TABLE ont_dataset_definition IS '不可变逻辑数据集定义，不含结果行';
COMMENT ON COLUMN ont_dataset_definition.manifest_id IS '数据集标识';
COMMENT ON COLUMN ont_dataset_definition.revision IS '定义版本';
COMMENT ON COLUMN ont_dataset_definition.definition IS '粒度、字段口径、输出结构、参数化只读 SQL 和规则来源依赖';
COMMENT ON COLUMN ont_dataset_definition.published_at IS '发布时间';
COMMENT ON COLUMN ont_dataset_definition.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_dataset_definition.creator IS '创建人名称';
COMMENT ON COLUMN ont_dataset_definition.create_time IS '创建时间';
