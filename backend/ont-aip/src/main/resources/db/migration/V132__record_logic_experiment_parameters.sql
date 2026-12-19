ALTER TABLE ont_aip_logic_eval_run
    ADD COLUMN experiment_parameters jsonb NOT NULL DEFAULT '[]'::jsonb,
    ADD CONSTRAINT ck_logic_eval_parameters CHECK (
        jsonb_typeof(experiment_parameters) = 'array'
        AND jsonb_array_length(experiment_parameters) <= 4
        AND (experiment_id IS NOT NULL OR experiment_parameters = '[]'::jsonb)
    );

COMMENT ON COLUMN ont_aip_logic_eval_run.experiment_parameters IS '按模型步骤排列的实验参数摘要，仅记录模型引用和候选序号，不保存指令内容';
