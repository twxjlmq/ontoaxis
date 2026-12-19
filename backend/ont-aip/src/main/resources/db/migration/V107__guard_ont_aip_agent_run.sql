CREATE UNIQUE INDEX ont_aip_agent_run_handoff ON ont_aip_agent_run(chat_id) WHERE chat_id IS NOT NULL;

ALTER TABLE ont_aip_agent_run ADD COLUMN expires_at timestamptz;
UPDATE ont_aip_agent_run SET expires_at=create_time + interval '180 seconds';
ALTER TABLE ont_aip_agent_run ALTER COLUMN expires_at SET NOT NULL;
COMMENT ON COLUMN ont_aip_agent_run.expires_at IS '本次请求接受成功结果的截止时间，未结束且已到期的运行按失败显示';
