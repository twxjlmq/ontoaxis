CREATE TABLE ont_dataset_quality_rule (
    manifest_id uuid NOT NULL,
    revision bigint NOT NULL,
    version bigint NOT NULL CHECK (version > 0),
    minimum_rows integer NOT NULL CHECK (minimum_rows >= 0),
    maximum_rows integer NOT NULL CHECK (maximum_rows = 0 OR maximum_rows >= minimum_rows),
    change_percent integer NOT NULL CHECK (change_percent BETWEEN 0 AND 100),
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (manifest_id, revision),
    FOREIGN KEY (manifest_id, revision) REFERENCES ont_dataset_definition(manifest_id, revision)
);
COMMENT ON TABLE ont_dataset_quality_rule IS '逻辑数据集各发布版本的行数检查规则';
COMMENT ON COLUMN ont_dataset_quality_rule.manifest_id IS '数据集标识';
COMMENT ON COLUMN ont_dataset_quality_rule.revision IS '数据集发布版本';
COMMENT ON COLUMN ont_dataset_quality_rule.version IS '规则并发版本，从一开始';
COMMENT ON COLUMN ont_dataset_quality_rule.minimum_rows IS '全量最少行数';
COMMENT ON COLUMN ont_dataset_quality_rule.maximum_rows IS '全量最多行数，零表示不限';
COMMENT ON COLUMN ont_dataset_quality_rule.change_percent IS '相对上次通过的全量结果允许的变动百分比，零表示不检查';
COMMENT ON COLUMN ont_dataset_quality_rule.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_dataset_quality_rule.creator IS '创建人名称';
COMMENT ON COLUMN ont_dataset_quality_rule.create_time IS '创建时间';
COMMENT ON COLUMN ont_dataset_quality_rule.updater_id IS '最近修改人身份标识';
COMMENT ON COLUMN ont_dataset_quality_rule.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_dataset_quality_rule.update_time IS '最近修改时间';

ALTER TABLE ont_dataset_run
    ADD COLUMN quality_version bigint,
    ADD COLUMN quality_full boolean,
    ADD COLUMN quality_status varchar(10),
    ADD COLUMN quality_reason varchar(512),
    ADD COLUMN quality_position bigint,
    ADD CONSTRAINT dataset_quality_terminal CHECK (
        quality_status IS NULL OR (
            purpose = 'BATCH' AND status IN ('SUCCEEDED','FAILED') AND quality_version IS NOT NULL
            AND quality_full IS NOT NULL AND quality_reason IS NOT NULL
            AND quality_status IN ('PASSED','WARNING','FAILED'))),
    ADD CONSTRAINT dataset_quality_position CHECK (
        (quality_position IS NOT NULL) = coalesce(quality_status IN ('WARNING','FAILED'),false)
        AND quality_position > 0);
COMMENT ON COLUMN ont_dataset_run.quality_version IS '读取开始时的规则版本，零表示默认检查';
COMMENT ON COLUMN ont_dataset_run.quality_full IS '是否请求全量范围，增量及筛选结果不作行数基准';
COMMENT ON COLUMN ont_dataset_run.quality_status IS '检查结论，通过、警告或失败';
COMMENT ON COLUMN ont_dataset_run.quality_reason IS '检查原因，不含业务行和外部错误详情';
COMMENT ON COLUMN ont_dataset_run.quality_position IS '数据集内检查异常序号，从一开始连续分配';
CREATE UNIQUE INDEX ont_dataset_quality_events ON ont_dataset_run(manifest_id, quality_position)
    WHERE quality_position IS NOT NULL;
CREATE INDEX ont_dataset_quality_reports ON ont_dataset_run(manifest_id, revision, ended_at DESC, id)
    WHERE quality_status IS NOT NULL;
CREATE INDEX ont_dataset_quality_baselines ON ont_dataset_run(manifest_id, revision, ended_at DESC, id)
    WHERE quality_status = 'PASSED' AND quality_full;
