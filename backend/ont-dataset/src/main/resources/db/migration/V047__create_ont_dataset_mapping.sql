CREATE TABLE ont_dataset_mapping (
    type_id uuid PRIMARY KEY,
    type_code varchar(64) NOT NULL,
    type_release bigint NOT NULL CHECK (type_release > 0),
    manifest_id uuid NOT NULL,
    revision bigint NOT NULL,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz,
    FOREIGN KEY (manifest_id, revision) REFERENCES ont_dataset_definition(manifest_id, revision)
);
CREATE INDEX ont_dataset_mapping_source ON ont_dataset_mapping(manifest_id, revision, type_code);
COMMENT ON TABLE ont_dataset_mapping IS '当前生效的对象类型到数据集版本的入边，历史定义由对象模块保留';
COMMENT ON COLUMN ont_dataset_mapping.type_id IS '对象类型稳定标识，每个类型最多有一个生效映射';
COMMENT ON COLUMN ont_dataset_mapping.type_code IS '已发布对象类型编码';
COMMENT ON COLUMN ont_dataset_mapping.type_release IS '生效的对象类型发布版本';
COMMENT ON COLUMN ont_dataset_mapping.manifest_id IS '数据集目录标识';
COMMENT ON COLUMN ont_dataset_mapping.revision IS '映射固定的数据集定义版本';
COMMENT ON COLUMN ont_dataset_mapping.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_dataset_mapping.creator IS '创建人名称';
COMMENT ON COLUMN ont_dataset_mapping.create_time IS '创建时间';
COMMENT ON COLUMN ont_dataset_mapping.updater_id IS '最近修改人身份标识';
COMMENT ON COLUMN ont_dataset_mapping.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_dataset_mapping.update_time IS '最近修改时间';
