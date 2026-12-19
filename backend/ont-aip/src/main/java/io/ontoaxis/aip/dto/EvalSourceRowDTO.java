package io.ontoaxis.aip.dto;

import java.util.Map;

/**
 * 仅供本次评估使用的可见属性值，不序列化到套件或历史。
 *
 * @param source 经核验的样本来源
 * @param inputs 授权范围内的目标输入
 * @param expected 映射的预期，未映射时为空字符串
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSourceRowDTO(EvalSourceDTO source, Map<String, String> inputs, String expected) {

	/** 调用期间固定输入。 */
	public EvalSourceRowDTO {
		inputs = Map.copyOf(inputs);
	}

	@Override
	public String toString() {
		return "EvalSourceRowDTO[redacted]";
	}
}
