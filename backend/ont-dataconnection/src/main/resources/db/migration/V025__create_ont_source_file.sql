CREATE TABLE ont_source_file (
    id varchar(50) PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    owner_name varchar(255) NOT NULL,
    folder_id varchar(50) REFERENCES ont_source_folder(id),
    display_name varchar(180),
    name varchar(180) NOT NULL,
    size_bytes bigint NOT NULL CHECK (size_bytes > 0),
    storage_key uuid NOT NULL UNIQUE,
    sha256 varchar(64),
    state varchar(24) NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    updater_id varchar(50),
    updater varchar(255),
    update_time timestamp,
    version bigint NOT NULL,
    CHECK (state IN ('UPLOADING','READY','BOUND','REMOVING','REMOVED')),
    CHECK (state NOT IN ('READY','BOUND') OR sha256 IS NOT NULL)
);
CREATE INDEX ont_source_file_owner ON ont_source_file(issuer,subject,created_at DESC,id DESC) WHERE state <> 'REMOVED';
CREATE INDEX ont_source_file_folder ON ont_source_file(folder_id, issuer, subject, created_at DESC, id DESC)
    WHERE state <> 'REMOVED';
COMMENT ON TABLE ont_source_file IS '数据接入原件及删除留痕';
COMMENT ON COLUMN ont_source_file.id IS '文件标识';
COMMENT ON COLUMN ont_source_file.issuer IS '身份源';
COMMENT ON COLUMN ont_source_file.subject IS '创建主体';
COMMENT ON COLUMN ont_source_file.owner_name IS '创建人';
COMMENT ON COLUMN ont_source_file.name IS '原始名称';
COMMENT ON COLUMN ont_source_file.size_bytes IS '配额占用字节';
COMMENT ON COLUMN ont_source_file.storage_key IS '隔离区存储键';
COMMENT ON COLUMN ont_source_file.sha256 IS '内容摘要';
COMMENT ON COLUMN ont_source_file.state IS '原件状态';
COMMENT ON COLUMN ont_source_file.created_at IS '创建时间';
COMMENT ON COLUMN ont_source_file.updated_at IS '更新时间';
COMMENT ON COLUMN ont_source_file.version IS '版本';
COMMENT ON COLUMN ont_source_file.folder_id IS '逻辑目录，空值为根目录，清理完成后解除关联';
COMMENT ON COLUMN ont_source_file.display_name IS '重命名后的显示名称，未设置时使用原始名称';
COMMENT ON COLUMN ont_source_file.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_source_file.creator IS '创建人';
COMMENT ON COLUMN ont_source_file.create_time IS '创建时间';
COMMENT ON COLUMN ont_source_file.updater_id IS '修改人标识';
COMMENT ON COLUMN ont_source_file.updater IS '修改人';
COMMENT ON COLUMN ont_source_file.update_time IS '最近修改时间';
