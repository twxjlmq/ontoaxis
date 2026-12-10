CREATE TABLE sys_initialization_state (
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    id varchar(50) PRIMARY KEY CHECK (id = '1'),
    initialized boolean NOT NULL DEFAULT false,
    initialization_version integer NOT NULL DEFAULT 1 CHECK (initialization_version > 0),
    completed_at timestamp,
    CHECK ((initialized AND completed_at IS NOT NULL) OR (NOT initialized AND completed_at IS NULL))
);

COMMENT ON TABLE sys_initialization_state IS '系统首次初始化的持久状态，不根据用户数或管理员数判断是否初始化';

COMMENT ON COLUMN sys_initialization_state.id IS '唯一状态行标识，固定为 1，由初始脚本创建';

COMMENT ON COLUMN sys_initialization_state.initialized IS '是否已完成首次初始化，完成后不因重启或授权撤销而重置';

COMMENT ON COLUMN sys_initialization_state.initialization_version IS '初始化流程版本，独立于应用发布版本';

COMMENT ON COLUMN sys_initialization_state.completed_at IS '首次初始化完成时间，未初始化时为空，与授权及审计同事务提交';

COMMENT ON COLUMN sys_initialization_state.create_time IS '创建时间';
