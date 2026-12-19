CREATE TABLE ont_wiki_source (
    entry_id uuid PRIMARY KEY REFERENCES ont_wiki_entry(id),
    origin jsonb NOT NULL CHECK (jsonb_typeof(origin)='object' AND origin->>'kind' IN ('TEXT','CHAT','ACTION','LOGIC')),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_wiki_source_lookup ON ont_wiki_source((origin->>'kind'),(origin->>'sourceId'));
COMMENT ON TABLE ont_wiki_source IS '知识草稿至发布历史共用的不可变来源';
COMMENT ON COLUMN ont_wiki_source.entry_id IS '对应词条标识';
COMMENT ON COLUMN ont_wiki_source.origin IS '固定来源标识、版本、提炼批次、时间、模型和提示词版本，不存业务原文';
COMMENT ON COLUMN ont_wiki_source.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_wiki_source.creator IS '创建人名称';
COMMENT ON COLUMN ont_wiki_source.create_time IS '创建时间';
