CREATE TABLE ont_workshop_lineage_branch (
    id uuid PRIMARY KEY,
    issuer text NOT NULL,
    name varchar(50) NOT NULL,
    version bigint NOT NULL CHECK (version > 0),
    status varchar(16) NOT NULL CHECK (status IN ('DRAFT', 'PROPOSED', 'DISCARDED', 'MERGED')),
    changes jsonb NOT NULL CHECK (jsonb_typeof(changes) = 'array' AND jsonb_array_length(changes) BETWEEN 1 AND 50),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_workshop_branch_owner ON ont_workshop_lineage_branch(issuer, creator_id, update_time DESC, id);
COMMENT ON TABLE ont_workshop_lineage_branch IS '个人工作流分支与函数变更提案';
COMMENT ON COLUMN ont_workshop_lineage_branch.id IS '分支标识';
COMMENT ON COLUMN ont_workshop_lineage_branch.issuer IS '身份签发方';
COMMENT ON COLUMN ont_workshop_lineage_branch.name IS '分支名称';
COMMENT ON COLUMN ont_workshop_lineage_branch.version IS '分支乐观锁版本';
COMMENT ON COLUMN ont_workshop_lineage_branch.status IS '草稿、已提交、已放弃或已合并';
COMMENT ON COLUMN ont_workshop_lineage_branch.changes IS '资源和函数引用版本清单，不含工作稿内容';
COMMENT ON COLUMN ont_workshop_lineage_branch.creator_id IS '创建者主体标识，限定分支归属';
COMMENT ON COLUMN ont_workshop_lineage_branch.creator IS '创建者';
COMMENT ON COLUMN ont_workshop_lineage_branch.create_time IS '创建时间';
COMMENT ON COLUMN ont_workshop_lineage_branch.updater_id IS '更新者标识';
COMMENT ON COLUMN ont_workshop_lineage_branch.updater IS '更新者';
COMMENT ON COLUMN ont_workshop_lineage_branch.update_time IS '更新时间';
