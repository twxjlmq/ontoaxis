package io.ontoaxis.aip.dto;

import java.util.Map;

/**
 * 评估样本固定来源，不保留对象业务值。
 *
 * @param setId 已保存的集合标识
 * @param setVersion 集合版本
 * @param bindings 输入名到可见属性编码的映射
 * @param expectedProperty 预期输出属性，留空使用手工期望
 * @param row 集合排序后从一开始的样本位置
 * @param fingerprint 预览时确认的样本指纹
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSourceDTO(String setId, long setVersion, Map<String, String> bindings, String expectedProperty,
		int row, String fingerprint) {

	/** 保持固定映射。 */
	public EvalSourceDTO {
		bindings = Map.copyOf(bindings);
	}

	@Override
	public String toString() {
		return "EvalSourceDTO[redacted]";
	}
}
