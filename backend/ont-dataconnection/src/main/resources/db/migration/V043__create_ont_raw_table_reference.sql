CREATE TABLE ont_raw_table_reference (
    table_id varchar(50) NOT NULL REFERENCES ont_raw_table(id),
    flow_id varchar(50) NOT NULL,
    release_no bigint NOT NULL CHECK(release_no>0),
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp NOT NULL,
    PRIMARY KEY (table_id, flow_id, release_no)
);
COMMENT ON TABLE ont_raw_table_reference IS '原始表的已发布规则引用，与不可变版本在同一事务保留';
COMMENT ON COLUMN ont_raw_table_reference.table_id IS '原始表登记标识';
COMMENT ON COLUMN ont_raw_table_reference.flow_id IS '消费管道标识';
COMMENT ON COLUMN ont_raw_table_reference.release_no IS '引用该结构的规则发布版本';
COMMENT ON COLUMN ont_raw_table_reference.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_raw_table_reference.creator IS '创建人';
COMMENT ON COLUMN ont_raw_table_reference.create_time IS '创建时间';
