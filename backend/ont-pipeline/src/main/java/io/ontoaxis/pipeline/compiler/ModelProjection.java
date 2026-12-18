package io.ontoaxis.pipeline.compiler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import io.ontoaxis.pipeline.dto.FlowFieldDTO;

/**
 * SQL 读取后填充模型结果。仅处理本次请求的内存行，原始输入列可被输出节点隐藏。
 *
 * @param inputs 明确选择的输入列，按查询末尾内部列的顺序排列
 * @param targets 当前输出实际保留的模型列名
 * @param generate 已绑定供应商、配额与提示词的调用
 * @author 乌草坡
 * @since 0.1.0
 */
public record ModelProjection(List<String> inputs, List<String> targets,
		Function<Map<String, String>, String> generate) {
	/**
	 * 同一结果可映射到多个输出名称，每行只调用一次。
	 * @param row 可见列及末尾的模型输入
	 * @param fields 可见输出结构
	 * @return 剥离内部字段的结果行
	 */
	public List<String> apply(List<String> row, List<FlowFieldDTO> fields) {
		List<String> result = new ArrayList<>(row.subList(0, fields.size()));
		if (targets.isEmpty())
			return result;
		Map<String, String> data = new LinkedHashMap<>();
		for (int i = 0; i < inputs.size(); i++)
			data.put(inputs.get(i), row.get(fields.size() + i));
		String value = generate.apply(data);
		for (int i = 0; i < fields.size(); i++) {
			if (targets.contains(fields.get(i).name()))
				result.set(i, value);
		}
		return result;
	}
}
