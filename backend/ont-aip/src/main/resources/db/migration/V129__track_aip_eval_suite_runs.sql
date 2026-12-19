ALTER TABLE ont_aip_agent_eval_run ADD COLUMN full_suite boolean NOT NULL DEFAULT false;
COMMENT ON COLUMN ont_aip_agent_eval_run.full_suite IS '完整运行标记，单例调试不参与历史基线';
-- 旧版单用例套件不能可靠区分调试与完整运行，仅回填同修订多用例的完整覆盖。
UPDATE ont_aip_agent_eval_run r SET full_suite=true FROM ont_aip_agent_eval s
WHERE s.agent_id=r.agent_id AND s.version=r.version AND jsonb_array_length(s.cases)>1
 AND jsonb_array_length(s.cases)=(SELECT count(DISTINCT coalesce((item->>'caseNumber')::int,n))
 FROM jsonb_array_elements(r.results) WITH ORDINALITY AS a(item,n));
CREATE INDEX ont_aip_agent_eval_complete ON ont_aip_agent_eval_run(agent_id,version,started_at DESC,id DESC) WHERE full_suite;
ALTER TABLE ont_aip_logic_eval_run ADD COLUMN full_suite boolean NOT NULL DEFAULT false;
COMMENT ON COLUMN ont_aip_logic_eval_run.full_suite IS '完整运行标记，单例调试不参与历史基线';
-- 旧版单用例套件不能可靠区分调试与完整运行，仅回填同修订多用例的完整覆盖。
UPDATE ont_aip_logic_eval_run r SET full_suite=true FROM ont_aip_logic_eval s
WHERE s.logic_id=r.logic_id AND s.version=r.version AND jsonb_array_length(s.cases)>1
 AND jsonb_array_length(s.cases)=(SELECT count(DISTINCT coalesce((item->>'caseNumber')::int,n))
 FROM jsonb_array_elements(r.results) WITH ORDINALITY AS a(item,n));
CREATE INDEX ont_aip_logic_eval_complete ON ont_aip_logic_eval_run(logic_id,version,started_at DESC,id DESC) WHERE full_suite;

ALTER TABLE ont_aip_logic_eval_run ADD COLUMN experiment_id uuid, ADD COLUMN variant varchar(255);
COMMENT ON COLUMN ont_aip_logic_eval_run.experiment_id IS '同次网格实验的标识，常规运行为空';
COMMENT ON COLUMN ont_aip_logic_eval_run.variant IS '模型、提示词序号和配置摘要，不含提示词正文';
