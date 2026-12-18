CREATE TABLE ont_object_schedule (
    type_id uuid PRIMARY KEY,
    release_no bigint NOT NULL,
    interval_minutes integer NOT NULL CHECK (interval_minutes=0 OR interval_minutes BETWEEN 15 AND 10080),
    next_run timestamptz,
    last_result varchar(255) NOT NULL DEFAULT '',
    version bigint NOT NULL DEFAULT 1 CHECK (version>0),
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (type_id,release_no) REFERENCES ont_object_type_release(type_id,release_no),
    CHECK ((interval_minutes=0) = (next_run IS NULL))
);
CREATE INDEX ont_object_schedule_due ON ont_object_schedule(next_run,type_id) WHERE next_run IS NOT NULL;
COMMENT ON TABLE ont_object_schedule IS '每个对象类型的定时全量同步计划';
COMMENT ON COLUMN ont_object_schedule.type_id IS '对象类型，执行身份取自类型负责人';
COMMENT ON COLUMN ont_object_schedule.release_no IS '固定的对象类型及映射版本';
COMMENT ON COLUMN ont_object_schedule.interval_minutes IS '执行间隔分钟，零为关闭';
COMMENT ON COLUMN ont_object_schedule.next_run IS '下次可领取时间，关闭时为空';
COMMENT ON COLUMN ont_object_schedule.last_result IS '最近一次执行摘要';
COMMENT ON COLUMN ont_object_schedule.version IS '计划配置版本';
COMMENT ON COLUMN ont_object_schedule.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_object_schedule.creator IS '创建人名称';
COMMENT ON COLUMN ont_object_schedule.create_time IS '创建时间';
COMMENT ON COLUMN ont_object_schedule.updater_id IS '更新人身份标识';
COMMENT ON COLUMN ont_object_schedule.updater IS '更新人名称';
COMMENT ON COLUMN ont_object_schedule.update_time IS '更新时间';
