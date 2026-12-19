CREATE TABLE ont_wiki_entry (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    status varchar(16) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','PENDING','PUBLISHED','RETIRED')),
    version bigint NOT NULL DEFAULT 1 CHECK (version > 0),
    latest_release bigint NOT NULL DEFAULT 0 CHECK (latest_release >= 0 AND latest_release < version),
    active boolean NOT NULL DEFAULT false CHECK (NOT active OR latest_release > 0),
    deleted_at timestamptz,
    definition jsonb NOT NULL,
    opinion varchar(500) NOT NULL DEFAULT '',
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_wiki_entry_owner ON ont_wiki_entry(issuer,subject,update_time DESC,id) WHERE deleted_at IS NULL;
COMMENT ON TABLE ont_wiki_entry IS '知识词条工作区及发布指针';
COMMENT ON COLUMN ont_wiki_entry.id IS '知识词条标识';
COMMENT ON COLUMN ont_wiki_entry.issuer IS '负责人身份签发方';
COMMENT ON COLUMN ont_wiki_entry.subject IS '负责人主体';
COMMENT ON COLUMN ont_wiki_entry.status IS '工作状态';
COMMENT ON COLUMN ont_wiki_entry.version IS '工作版本';
COMMENT ON COLUMN ont_wiki_entry.latest_release IS '最近发布序号';
COMMENT ON COLUMN ont_wiki_entry.active IS '当前发布是否仍对正式检索开放';
COMMENT ON COLUMN ont_wiki_entry.deleted_at IS '软删除时间';
COMMENT ON COLUMN ont_wiki_entry.definition IS '标题、目录、正文、适用时间、来源与本体引用';
COMMENT ON COLUMN ont_wiki_entry.opinion IS '最近审核或处理意见';
COMMENT ON COLUMN ont_wiki_entry.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_wiki_entry.creator IS '创建人名称';
COMMENT ON COLUMN ont_wiki_entry.create_time IS '创建时间';
COMMENT ON COLUMN ont_wiki_entry.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_wiki_entry.updater IS '更新人名称';
COMMENT ON COLUMN ont_wiki_entry.update_time IS '更新时间';
