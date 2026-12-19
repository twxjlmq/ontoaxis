CREATE TABLE ont_wiki_chunk (
    entry_id uuid NOT NULL,
    release_no bigint NOT NULL,
    chunk_no integer NOT NULL CHECK (chunk_no > 0),
    page_no integer NOT NULL CHECK (page_no >= 0),
    start_pos integer NOT NULL CHECK (start_pos >= 0),
    end_pos integer NOT NULL CHECK (end_pos > start_pos),
    embedding real[] NOT NULL CHECK (array_ndims(embedding) = 1 AND cardinality(embedding) BETWEEN 1 AND 16000 AND array_position(embedding,NULL) IS NULL),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (entry_id,release_no,chunk_no),
    FOREIGN KEY (entry_id,release_no) REFERENCES ont_wiki_release(entry_id,release_no) ON DELETE CASCADE
);
COMMENT ON TABLE ont_wiki_chunk IS '正式知识分块向量，模型空间受所属词条约束，重建时同事务整体替换';
COMMENT ON COLUMN ont_wiki_chunk.entry_id IS '所属词条标识';
COMMENT ON COLUMN ont_wiki_chunk.release_no IS '知识发布版本';
COMMENT ON COLUMN ont_wiki_chunk.chunk_no IS '当前版本的分块序号，从一开始';
COMMENT ON COLUMN ont_wiki_chunk.page_no IS 'PDF 页码，零表示普通正文';
COMMENT ON COLUMN ont_wiki_chunk.start_pos IS '原文起始码点，从零开始';
COMMENT ON COLUMN ont_wiki_chunk.end_pos IS '原文结束码点，不包含此位置';
COMMENT ON COLUMN ont_wiki_chunk.embedding IS '片段检索向量';
COMMENT ON COLUMN ont_wiki_chunk.creator_id IS '建索引人标识';
COMMENT ON COLUMN ont_wiki_chunk.creator IS '建索引人名称';
COMMENT ON COLUMN ont_wiki_chunk.create_time IS '建立时间';
