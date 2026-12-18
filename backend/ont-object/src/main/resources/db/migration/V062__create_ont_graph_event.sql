CREATE TABLE ont_graph_event (
    scope_id uuid NOT NULL,
    position_no bigint NOT NULL,
    entity_id uuid NOT NULL,
    type_id uuid NOT NULL,
    version bigint NOT NULL,
    source_id uuid,
    target_id uuid,
    valid_from timestamptz,
    valid_to timestamptz,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (scope_id,position_no),
    UNIQUE (scope_id,type_id,entity_id,version)
);
COMMENT ON TABLE ont_graph_event IS '由当前状态变更产生的可重放事件，只含标识、版本和关系时间';
COMMENT ON COLUMN ont_graph_event.scope_id IS '投影范围标识';
COMMENT ON COLUMN ont_graph_event.position_no IS '同一范围内连续的事件号';
COMMENT ON COLUMN ont_graph_event.entity_id IS '实例或关联标识';
COMMENT ON COLUMN ont_graph_event.type_id IS '所属类型标识';
COMMENT ON COLUMN ont_graph_event.version IS '业务版本';
COMMENT ON COLUMN ont_graph_event.source_id IS '起点标识，对象事件为空';
COMMENT ON COLUMN ont_graph_event.target_id IS '终点标识，对象事件为空';
COMMENT ON COLUMN ont_graph_event.valid_from IS '关联生效时间';
COMMENT ON COLUMN ont_graph_event.valid_to IS '关联失效时间';
COMMENT ON COLUMN ont_graph_event.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_graph_event.creator IS '创建人名称';
COMMENT ON COLUMN ont_graph_event.create_time IS '创建时间';
