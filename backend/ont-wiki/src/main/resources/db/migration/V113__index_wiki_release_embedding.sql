ALTER TABLE ont_wiki_entry
    ADD COLUMN embedding real[],
    ADD COLUMN embedding_provider varchar(64),
    ADD COLUMN embedding_version bigint,
    ADD COLUMN embedding_model varchar(128),
    ADD COLUMN embedding_dimensions integer,
    ADD COLUMN embedding_release bigint,
    ADD CONSTRAINT ont_wiki_embedding_complete CHECK (
        num_nonnulls(embedding, embedding_provider, embedding_version, embedding_model, embedding_dimensions, embedding_release) = 0
        OR (num_nonnulls(embedding, embedding_provider, embedding_version, embedding_model, embedding_dimensions, embedding_release) = 6
            AND embedding_version >= 0 AND embedding_release BETWEEN 1 AND latest_release
            AND embedding_dimensions BETWEEN 1 AND 16000 AND cardinality(embedding) = embedding_dimensions
            AND array_ndims(embedding) = 1 AND array_position(embedding, NULL) IS NULL)
    );
COMMENT ON COLUMN ont_wiki_entry.embedding IS '生效发布版标题与正文摘录的可重建检索向量，不属于发布内容';
COMMENT ON COLUMN ont_wiki_entry.embedding_provider IS '生成向量的模型提供商标识';
COMMENT ON COLUMN ont_wiki_entry.embedding_version IS '生成向量的提供商注册版本';
COMMENT ON COLUMN ont_wiki_entry.embedding_model IS '生成向量的模型名称';
COMMENT ON COLUMN ont_wiki_entry.embedding_dimensions IS '向量的维度';
COMMENT ON COLUMN ont_wiki_entry.embedding_release IS '生成向量所依据的发布序号';
