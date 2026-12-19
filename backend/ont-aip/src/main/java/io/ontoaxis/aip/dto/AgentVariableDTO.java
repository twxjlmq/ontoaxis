package io.ontoaxis.aip.dto;

/**
 * 应用状态变量。
 *
 * @param name 变量名
 * @param description 变量说明
 * @param kind 变量类型
 * @param value 字符串初始值
 * @param visible 是否直接向模型提供变量值
 * @param objectTypeId 对象类型标识
 * @param setId 保存的集合标识
 * @param setVersion 固定集合版本，未选传零
 * @param outputFrom 自动更新集合的对象查询或集合上下文名称，空串关闭
 * @param citationFrom 选择对象引用时更新集合的来源名称，空串关闭
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentVariableDTO(String name, String description, String kind, String value, Boolean visible,
		String objectTypeId, String setId, Long setVersion, String outputFrom, String citationFrom) {

	/**
	 * 对旧版本定义补齐未启用的输出映射。
	 */
	public AgentVariableDTO {
		outputFrom = outputFrom == null ? "" : outputFrom;
		citationFrom = citationFrom == null ? "" : citationFrom;
	}

	/**
	 * 未声明集合回写的调用沿用初始行为。
	 * @param name 变量名
	 * @param description 变量说明
	 * @param kind 变量类型
	 * @param value 字符串初始值
	 * @param visible 是否直接向模型提供变量值
	 * @param objectTypeId 对象类型标识
	 * @param setId 保存的集合标识
	 * @param setVersion 固定集合版本，未选传零
	 */
	public AgentVariableDTO(String name, String description, String kind, String value, Boolean visible,
			String objectTypeId, String setId, Long setVersion) {
		this(name, description, kind, value, visible, objectTypeId, setId, setVersion, "", "");
	}

	@Override
	public String toString() {
		return "AgentVariableDTO[redacted]";
	}
}
