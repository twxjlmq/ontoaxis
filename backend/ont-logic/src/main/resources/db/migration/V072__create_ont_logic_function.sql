CREATE TABLE ont_logic_function (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    owner_name varchar(25),
    code varchar(64) NOT NULL,
    definition jsonb NOT NULL,
    version bigint NOT NULL DEFAULT 1 CHECK (version > 0),
    latest_release bigint NOT NULL DEFAULT 0 CHECK (latest_release >= 0),
    published_version bigint NOT NULL DEFAULT 0 CHECK (published_version BETWEEN 0 AND version),
    deleted_at timestamptz,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    CHECK (definition->>'code'=code),
    CHECK ((latest_release=0)=(published_version=0)),
    CHECK (deleted_at IS NULL OR latest_release=0)
);
CREATE UNIQUE INDEX ont_logic_function_code ON ont_logic_function(issuer,subject,lower(code)) WHERE deleted_at IS NULL;
CREATE INDEX ont_logic_function_list ON ont_logic_function(issuer,subject,update_time DESC,id) WHERE deleted_at IS NULL;

COMMENT ON TABLE ont_logic_function IS 'Logic 函数工作定义及最近一次发布位置';
COMMENT ON COLUMN ont_logic_function.id IS '函数稳定标识';
COMMENT ON COLUMN ont_logic_function.issuer IS '负责人身份签发者';
COMMENT ON COLUMN ont_logic_function.subject IS '负责人稳定身份标识';
COMMENT ON COLUMN ont_logic_function.owner_name IS '负责人显示名称';
COMMENT ON COLUMN ont_logic_function.code IS '函数 API 名称，首次发布后固定';
COMMENT ON COLUMN ont_logic_function.definition IS '参数、受控计算块、输出和测试用例的工作定义';
COMMENT ON COLUMN ont_logic_function.version IS '保存及发布共用的乐观锁版本';
COMMENT ON COLUMN ont_logic_function.latest_release IS '最新发布序号，零表示尚未发布';
COMMENT ON COLUMN ont_logic_function.published_version IS '最近发布时工作定义的乐观锁版本';
COMMENT ON COLUMN ont_logic_function.deleted_at IS '未发布草稿的删除时间';
COMMENT ON COLUMN ont_logic_function.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_logic_function.creator IS '创建人名称';
COMMENT ON COLUMN ont_logic_function.create_time IS '创建时间';
COMMENT ON COLUMN ont_logic_function.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_logic_function.updater IS '更新人名称';
COMMENT ON COLUMN ont_logic_function.update_time IS '更新时间';
