CREATE TABLE ont_object_type_release (
    type_id uuid NOT NULL REFERENCES ont_object_type(id),
    release_no bigint NOT NULL CHECK (release_no > 0),
    definition jsonb NOT NULL,
    schema_json jsonb NOT NULL,
    published_at timestamptz NOT NULL DEFAULT now(),
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz GENERATED ALWAYS AS (published_at) STORED,
    PRIMARY KEY (type_id, release_no)
);
COMMENT ON TABLE ont_object_type_release IS '不可变对象类型及映射发布版本';
COMMENT ON COLUMN ont_object_type_release.type_id IS '所属对象类型标识';
COMMENT ON COLUMN ont_object_type_release.release_no IS '从一递增的发布版本';
COMMENT ON COLUMN ont_object_type_release.definition IS '发布时的属性、业务标识和固定数据集映射';
COMMENT ON COLUMN ont_object_type_release.schema_json IS '根据已校验属性生成的 JSON Schema 约束';
COMMENT ON COLUMN ont_object_type_release.published_at IS '发布事务时间';
COMMENT ON COLUMN ont_object_type_release.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_object_type_release.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_type_release.create_time IS '创建时间';
