CREATE TABLE ont_object_instance (
    id uuid PRIMARY KEY,
    type_id uuid NOT NULL,
    business_key varchar(512) NOT NULL,
    title text NOT NULL,
    properties jsonb NOT NULL,
    version bigint NOT NULL CHECK (version>0),
    run_id uuid NOT NULL,
    baseline_run_id uuid NOT NULL REFERENCES ont_object_sync_run(id),
    release_no bigint NOT NULL,
    deletion_candidate boolean NOT NULL DEFAULT false,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    UNIQUE (type_id,business_key),
    FOREIGN KEY (type_id,run_id,release_no) REFERENCES ont_object_sync_run(type_id,id,release_no)
);
CREATE INDEX ont_object_instance_recent ON ont_object_instance(type_id,update_time DESC,id);
CREATE INDEX ont_object_instance_run ON ont_object_instance(run_id);
COMMENT ON TABLE ont_object_instance IS '已提交的对象实例，按类型与业务键确定唯一身份';
COMMENT ON COLUMN ont_object_instance.id IS '内部稳定标识';
COMMENT ON COLUMN ont_object_instance.type_id IS '所属类型';
COMMENT ON COLUMN ont_object_instance.business_key IS '规范化主键';
COMMENT ON COLUMN ont_object_instance.title IS '标题属性或主键';
COMMENT ON COLUMN ont_object_instance.properties IS '按属性编码保存的精确值';
COMMENT ON COLUMN ont_object_instance.version IS '实例版本';
COMMENT ON COLUMN ont_object_instance.run_id IS '最近产生变更的同步';
COMMENT ON COLUMN ont_object_instance.baseline_run_id IS '确认当前来源范围的同步，切换数据集版本且值不变时仅更新此标识';
COMMENT ON COLUMN ont_object_instance.release_no IS '最近变更所用的类型和映射版本';
COMMENT ON COLUMN ont_object_instance.deletion_candidate IS '同范围完整读取后待确认删除';
COMMENT ON COLUMN ont_object_instance.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_object_instance.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_instance.create_time IS '创建时间';
COMMENT ON COLUMN ont_object_instance.updater_id IS '最近修改人身份标识';
COMMENT ON COLUMN ont_object_instance.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_object_instance.update_time IS '最近修改时间';
