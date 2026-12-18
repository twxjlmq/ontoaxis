CREATE TABLE ont_link_instance (
    id uuid PRIMARY KEY,
    type_id uuid NOT NULL,
    run_id uuid NOT NULL,
    release_no bigint NOT NULL,
    source_id uuid NOT NULL REFERENCES ont_object_instance(id),
    target_id uuid NOT NULL REFERENCES ont_object_instance(id),
    version bigint NOT NULL DEFAULT 1 CHECK(version>0),
    properties jsonb NOT NULL,
    valid_from timestamptz NOT NULL,
    valid_to timestamptz,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY(type_id,run_id,release_no) REFERENCES ont_link_sync_run(type_id,id,release_no),
    CHECK(valid_to IS NULL OR valid_to>valid_from)
);
CREATE UNIQUE INDEX ont_link_current ON ont_link_instance(type_id,source_id,target_id) WHERE valid_to IS NULL;
CREATE INDEX ont_link_forward ON ont_link_instance(source_id,type_id,valid_from,valid_to);
CREATE INDEX ont_link_reverse ON ont_link_instance(target_id,type_id,valid_from,valid_to);
COMMENT ON TABLE ont_link_instance IS '有业务有效期的有向关联事实';
COMMENT ON COLUMN ont_link_instance.id IS '稳定的关联实例标识';
COMMENT ON COLUMN ont_link_instance.type_id IS '关联类型';
COMMENT ON COLUMN ont_link_instance.run_id IS '首次建立该区间的运行';
COMMENT ON COLUMN ont_link_instance.release_no IS '关联类型版本';
COMMENT ON COLUMN ont_link_instance.source_id IS '来源实例';
COMMENT ON COLUMN ont_link_instance.target_id IS '目标实例';
COMMENT ON COLUMN ont_link_instance.version IS '关联实例版本';
COMMENT ON COLUMN ont_link_instance.properties IS '属性快照';
COMMENT ON COLUMN ont_link_instance.valid_from IS '业务生效时间，含';
COMMENT ON COLUMN ont_link_instance.valid_to IS '业务终止时间，不含';
COMMENT ON COLUMN ont_link_instance.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_link_instance.creator IS '创建人名称';
COMMENT ON COLUMN ont_link_instance.create_time IS '创建时间';
COMMENT ON COLUMN ont_link_instance.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_link_instance.updater IS '更新人名称';
COMMENT ON COLUMN ont_link_instance.update_time IS '更新时间';
