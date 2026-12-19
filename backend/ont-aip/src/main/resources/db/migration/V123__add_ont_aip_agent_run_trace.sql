ALTER TABLE ont_aip_agent_run
    ADD COLUMN trace jsonb NOT NULL DEFAULT '[]'::jsonb CHECK (jsonb_typeof(trace) = 'array');

COMMENT ON COLUMN ont_aip_agent_run.trace IS '助手执行轨迹，按开始时间记录父子段和安全摘要，旧记录或运行中为空数组';
