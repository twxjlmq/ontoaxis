ALTER TABLE ont_aip_agent_revision
    ADD COLUMN function_enabled boolean NOT NULL DEFAULT false,
    ADD COLUMN function_epoch bigint NOT NULL DEFAULT 0 CHECK (function_epoch >= 0),
    ADD COLUMN function_updated_at timestamptz,
    ADD COLUMN function_updater_id varchar(255),
    ADD COLUMN function_updater varchar(25),
    ADD CONSTRAINT ont_aip_agent_function_state CHECK (
        (NOT function_enabled OR published_at IS NOT NULL)
        AND ((function_epoch = 0 AND function_updated_at IS NULL AND function_updater_id IS NULL AND NOT function_enabled)
          OR (function_epoch > 0 AND function_updated_at IS NOT NULL AND function_updater_id IS NOT NULL AND published_at IS NOT NULL))
    );
COMMENT ON COLUMN ont_aip_agent_revision.function_enabled IS '当前助手版本是否允许作为只读函数调用，默认关闭';
COMMENT ON COLUMN ont_aip_agent_revision.function_epoch IS '函数启停代次，首次开启前为零，每次实际切换递增';
COMMENT ON COLUMN ont_aip_agent_revision.function_updated_at IS '最近一次切换函数开放状态的时间，未切换为空';
COMMENT ON COLUMN ont_aip_agent_revision.function_updater_id IS '最近一次切换函数开放状态的操作人标识，未切换为空';
COMMENT ON COLUMN ont_aip_agent_revision.function_updater IS '最近一次切换函数开放状态的操作人名称，不可用时为空';
