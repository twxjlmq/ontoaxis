ALTER TABLE ont_aip_execution_span ADD COLUMN input_tokens integer;
ALTER TABLE ont_aip_execution_span ADD COLUMN output_tokens integer;
COMMENT ON COLUMN ont_aip_execution_span.input_tokens IS '直接模型调用上报的输入 Token 数，未上报为空';
COMMENT ON COLUMN ont_aip_execution_span.output_tokens IS '直接模型调用上报的输出 Token 数，未上报为空';
