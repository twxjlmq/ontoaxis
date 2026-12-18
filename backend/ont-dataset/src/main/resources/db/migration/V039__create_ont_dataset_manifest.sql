CREATE TABLE ont_dataset_manifest (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    producer_id uuid,
    output_id varchar(64) NOT NULL,
    owner_name varchar(255) NOT NULL,
    name varchar(100) NOT NULL,
    category varchar(80) NOT NULL,
    grain varchar(300) NOT NULL,
    description varchar(1000) NOT NULL,
    current_version bigint NOT NULL,
    latest_version bigint NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    deleted boolean NOT NULL DEFAULT false,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_dataset_owner ON ont_dataset_manifest(issuer,subject,update_time DESC,id);
CREATE UNIQUE INDEX ont_dataset_output ON ont_dataset_manifest(issuer,subject,producer_id,output_id)
    WHERE NOT deleted AND producer_id IS NOT NULL;
COMMENT ON TABLE ont_dataset_manifest IS '逻辑数据集目录与当前定义引用';
COMMENT ON COLUMN ont_dataset_manifest.id IS '数据集标识';
COMMENT ON COLUMN ont_dataset_manifest.issuer IS '负责人身份签发方';
COMMENT ON COLUMN ont_dataset_manifest.subject IS '负责人主体';
COMMENT ON COLUMN ont_dataset_manifest.producer_id IS '负责后续部署的管道标识，解除更新关系后为空';
COMMENT ON COLUMN ont_dataset_manifest.output_id IS '创建数据集的管道输出节点标识';
COMMENT ON COLUMN ont_dataset_manifest.owner_name IS '负责人显示名';
COMMENT ON COLUMN ont_dataset_manifest.name IS '名称';
COMMENT ON COLUMN ont_dataset_manifest.category IS '目录分类';
COMMENT ON COLUMN ont_dataset_manifest.grain IS '一行代表的业务含义';
COMMENT ON COLUMN ont_dataset_manifest.description IS '用途说明';
COMMENT ON COLUMN ont_dataset_manifest.current_version IS '当前定义版本';
COMMENT ON COLUMN ont_dataset_manifest.latest_version IS '最后发布版本';
COMMENT ON COLUMN ont_dataset_manifest.version IS '目录并发版本';
COMMENT ON COLUMN ont_dataset_manifest.deleted IS '从可用数据集移除，历史记录保留';
COMMENT ON COLUMN ont_dataset_manifest.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_dataset_manifest.creator IS '创建人名称';
COMMENT ON COLUMN ont_dataset_manifest.create_time IS '创建时间';
COMMENT ON COLUMN ont_dataset_manifest.updater_id IS '最近修改人身份标识';
COMMENT ON COLUMN ont_dataset_manifest.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_dataset_manifest.update_time IS '最近修改时间';
