CREATE TABLE ont_source_folder (
    id varchar(50) PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    parent_id varchar(50) REFERENCES ont_source_folder(id),
    name varchar(80) NOT NULL,
    document_default boolean NOT NULL DEFAULT false,
    document_source_id varchar(50),
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    updater_id varchar(50),
    updater varchar(255),
    update_time timestamp,
    version bigint NOT NULL,
    CONSTRAINT ont_document_folder_owner CHECK (document_source_id IS NULL OR document_default),
    CHECK (parent_id <> id),
    UNIQUE NULLS NOT DISTINCT (issuer, subject, parent_id, name)
);
CREATE UNIQUE INDEX ont_document_source_default ON ont_source_folder(document_source_id)
    WHERE document_source_id IS NOT NULL;
COMMENT ON TABLE ont_source_folder IS '个人接入文件的逻辑目录';
COMMENT ON COLUMN ont_source_folder.id IS '逻辑目录标识';
COMMENT ON COLUMN ont_source_folder.issuer IS '身份签发者';
COMMENT ON COLUMN ont_source_folder.subject IS '所属用户标识';
COMMENT ON COLUMN ont_source_folder.parent_id IS '父目录标识，空值表示根目录下的一级目录';
COMMENT ON COLUMN ont_source_folder.name IS '同级唯一的目录名';
COMMENT ON COLUMN ont_source_folder.version IS '修改和删除的乐观锁版本';
COMMENT ON COLUMN ont_source_folder.document_default IS '文档来源上传时自动分配的目录';
COMMENT ON COLUMN ont_source_folder.document_source_id IS '使用本目录作为默认上传位置的文档来源，首次登记前为空';
COMMENT ON COLUMN ont_source_folder.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_source_folder.creator IS '创建人';
COMMENT ON COLUMN ont_source_folder.create_time IS '创建时间';
COMMENT ON COLUMN ont_source_folder.updater_id IS '修改人标识';
COMMENT ON COLUMN ont_source_folder.updater IS '修改人';
COMMENT ON COLUMN ont_source_folder.update_time IS '最近修改时间';
