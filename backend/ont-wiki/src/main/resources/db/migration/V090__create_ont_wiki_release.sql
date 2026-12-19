CREATE TABLE ont_wiki_release (
    entry_id uuid NOT NULL REFERENCES ont_wiki_entry(id),
    release_no bigint NOT NULL CHECK (release_no > 0),
    version bigint NOT NULL CHECK (version > 0),
    definition jsonb NOT NULL,
    opinion varchar(500) NOT NULL DEFAULT '',
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (entry_id,release_no),
    UNIQUE (entry_id,version)
);
COMMENT ON TABLE ont_wiki_release IS '知识词条不可变发布快照';
COMMENT ON COLUMN ont_wiki_release.entry_id IS '知识词条标识';
COMMENT ON COLUMN ont_wiki_release.release_no IS '不可变发布序号';
COMMENT ON COLUMN ont_wiki_release.version IS '发布时的工作版本';
COMMENT ON COLUMN ont_wiki_release.definition IS '标题、目录、正文、适用时间、来源与本体引用';
COMMENT ON COLUMN ont_wiki_release.opinion IS '最近审核或处理意见';
COMMENT ON COLUMN ont_wiki_release.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_wiki_release.creator IS '创建人名称';
COMMENT ON COLUMN ont_wiki_release.create_time IS '创建时间';
