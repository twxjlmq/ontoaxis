CREATE TABLE ont_object_type_reference (
    type_id uuid NOT NULL,
    release_no bigint NOT NULL,
    property_code varchar(64) NOT NULL,
    target_id uuid NOT NULL REFERENCES ont_object_type(id),
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz DEFAULT now(),
    PRIMARY KEY (type_id, property_code),
    FOREIGN KEY (type_id, release_no) REFERENCES ont_object_type_release(type_id, release_no)
);
CREATE INDEX ont_object_type_reference_target ON ont_object_type_reference(target_id);
COMMENT ON TABLE ont_object_type_reference IS '当前对象类型的引用，删除时释放出边';
COMMENT ON COLUMN ont_object_type_reference.type_id IS '声明引用的对象类型标识';
COMMENT ON COLUMN ont_object_type_reference.release_no IS '声明引用的生效版本';
COMMENT ON COLUMN ont_object_type_reference.property_code IS '引用属性编码，保留字 $replacement 表示替代类型';
COMMENT ON COLUMN ont_object_type_reference.target_id IS '目标类型标识，跟随其兼容的已发布版本';
COMMENT ON COLUMN ont_object_type_reference.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_object_type_reference.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_type_reference.create_time IS '创建时间';
