CREATE TABLE ont_logic_release (
    function_id uuid NOT NULL REFERENCES ont_logic_function(id),
    release_no bigint NOT NULL CHECK (release_no > 0),
    version bigint NOT NULL CHECK (version > 0),
    definition jsonb NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (function_id, release_no),
    UNIQUE (function_id, version)
);

COMMENT ON TABLE ont_logic_release IS '按函数和发布序号读取的不可变定义';
COMMENT ON COLUMN ont_logic_release.function_id IS '函数稳定标识';
COMMENT ON COLUMN ont_logic_release.release_no IS '发布序号';
COMMENT ON COLUMN ont_logic_release.version IS '发布时工作定义的乐观锁版本';
COMMENT ON COLUMN ont_logic_release.definition IS '经校验的函数定义快照';
COMMENT ON COLUMN ont_logic_release.creator_id IS '发布人标识';
COMMENT ON COLUMN ont_logic_release.creator IS '发布人名称';
COMMENT ON COLUMN ont_logic_release.create_time IS '发布时间';
