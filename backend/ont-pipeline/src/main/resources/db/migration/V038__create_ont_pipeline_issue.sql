CREATE TABLE ont_pipeline_issue (
    id uuid PRIMARY KEY,
    run_id uuid NOT NULL REFERENCES ont_pipeline_run(id),
    node_id varchar(64) NOT NULL,
    reason varchar(256) NOT NULL,
    owner varchar(255) NOT NULL DEFAULT '',
    status varchar(20) NOT NULL DEFAULT 'OPEN',
    recheck_id uuid REFERENCES ont_pipeline_run(id)
);
CREATE INDEX ont_pipeline_issue_run ON ont_pipeline_issue(run_id);
COMMENT ON TABLE ont_pipeline_issue IS '原始质量证据及复验关联';
COMMENT ON COLUMN ont_pipeline_issue.id IS '问题标识';
COMMENT ON COLUMN ont_pipeline_issue.run_id IS '发现问题的运行';
COMMENT ON COLUMN ont_pipeline_issue.node_id IS '问题规则节点';
COMMENT ON COLUMN ont_pipeline_issue.reason IS '受控原因和命中数';
COMMENT ON COLUMN ont_pipeline_issue.owner IS '处理人显示名';
COMMENT ON COLUMN ont_pipeline_issue.status IS '处置状态';
COMMENT ON COLUMN ont_pipeline_issue.recheck_id IS '通过复验的运行';
