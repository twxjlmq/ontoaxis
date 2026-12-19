CREATE TABLE ont_graph_view (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    start_id uuid NOT NULL,
    name varchar(80) NOT NULL CHECK (length(trim(name)) > 0),
    definition jsonb NOT NULL CHECK (jsonb_typeof(definition) = 'object'
        AND definition->>'startId' IS NOT NULL AND (definition->>'startId')::uuid = start_id),
    table_mode boolean NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ont_graph_view_name ON ont_graph_view(issuer,subject,start_id,lower(name));

COMMENT ON TABLE ont_graph_view IS '个人图分析视图，只保存查询条件和展示方式';
COMMENT ON COLUMN ont_graph_view.id IS '视图标识';
COMMENT ON COLUMN ont_graph_view.issuer IS '所属用户身份签发方';
COMMENT ON COLUMN ont_graph_view.subject IS '所属用户主体标识';
COMMENT ON COLUMN ont_graph_view.start_id IS '起点对象标识';
COMMENT ON COLUMN ont_graph_view.name IS '同一负责人、同一起点下唯一的视图名称';
COMMENT ON COLUMN ont_graph_view.definition IS '有界关联遍历条件，不含业务结果';
COMMENT ON COLUMN ont_graph_view.table_mode IS '是否以表格展示';
COMMENT ON COLUMN ont_graph_view.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_graph_view.creator IS '创建人名称';
COMMENT ON COLUMN ont_graph_view.create_time IS '创建时间';
