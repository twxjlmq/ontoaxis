CREATE TABLE ont_aip_eval_suite (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    version bigint NOT NULL CHECK (version > 0),
    definition jsonb NOT NULL CHECK (jsonb_typeof(definition)='object'
        AND jsonb_array_length(definition->'targets') BETWEEN 1 AND 4
        AND jsonb_array_length(definition->'cases') BETWEEN 1 AND 8
        AND jsonb_array_length(definition->'metrics') BETWEEN 0 AND 8),
    deleted_at timestamptz,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_aip_eval_suite_recent ON ont_aip_eval_suite(issuer,subject,update_time DESC,id DESC) WHERE deleted_at IS NULL;
COMMENT ON TABLE ont_aip_eval_suite IS '个人多目标评估套件';
COMMENT ON COLUMN ont_aip_eval_suite.id IS '套件标识';
COMMENT ON COLUMN ont_aip_eval_suite.issuer IS '身份签发方';
COMMENT ON COLUMN ont_aip_eval_suite.subject IS '本人身份';
COMMENT ON COLUMN ont_aip_eval_suite.version IS '当前修订号';
COMMENT ON COLUMN ont_aip_eval_suite.definition IS '发布目标、测试用例、参数映射及指标定义';
COMMENT ON COLUMN ont_aip_eval_suite.deleted_at IS '移除时间';
COMMENT ON COLUMN ont_aip_eval_suite.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_aip_eval_suite.creator IS '创建人';
COMMENT ON COLUMN ont_aip_eval_suite.create_time IS '创建时间';
COMMENT ON COLUMN ont_aip_eval_suite.updater_id IS '修改人标识';
COMMENT ON COLUMN ont_aip_eval_suite.updater IS '修改人';
COMMENT ON COLUMN ont_aip_eval_suite.update_time IS '修改时间';
