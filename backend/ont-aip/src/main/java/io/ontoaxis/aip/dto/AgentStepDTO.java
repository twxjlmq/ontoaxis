package io.ontoaxis.aip.dto;

/**
 * 助手可观察步骤
 *
 * @param kind 调用类型
 * @param name 名称
 * @param elapsedMs 用时毫秒
 * @param page 当前召回的 PDF 页码，零表示无页码
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentStepDTO(String kind, String name, long elapsedMs, int page) {
	/**
	 * 创建不含 PDF 引用的步骤。
	 * @param kind 调用类型
	 * @param name 步骤名称
	 * @param elapsedMs 用时毫秒
	 */
	public AgentStepDTO(String kind, String name, long elapsedMs) {
		this(kind, name, elapsedMs, 0);
	}

	@Override
	public String toString() {
		return "AgentStepDTO[redacted]";
	}
}
