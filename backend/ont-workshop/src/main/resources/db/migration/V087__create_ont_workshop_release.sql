CREATE TABLE ont_workshop_release (
    app_id uuid NOT NULL REFERENCES ont_workshop_app(id),
    release_no bigint NOT NULL CHECK (release_no > 0),
    version bigint NOT NULL CHECK (version > 0),
    definition jsonb NOT NULL,
    restored_from bigint CHECK (restored_from < release_no),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (app_id,release_no),
    UNIQUE (app_id,version),
    FOREIGN KEY (app_id,restored_from) REFERENCES ont_workshop_release(app_id,release_no)
);
COMMENT ON TABLE ont_workshop_release IS '业务应用不可变发布快照';
COMMENT ON COLUMN ont_workshop_release.app_id IS '业务应用标识';
COMMENT ON COLUMN ont_workshop_release.release_no IS '应用内递增的发布序号，从一开始';
COMMENT ON COLUMN ont_workshop_release.version IS '发布生效时的工作版本';
COMMENT ON COLUMN ont_workshop_release.definition IS '通过发布校验的页面、分区、组件和变量';
COMMENT ON COLUMN ont_workshop_release.restored_from IS '回退时选取的历史发布序号，常规发布为空';
COMMENT ON COLUMN ont_workshop_release.creator_id IS '发布人标识';
COMMENT ON COLUMN ont_workshop_release.creator IS '发布人名称';
COMMENT ON COLUMN ont_workshop_release.create_time IS '发布时间';
