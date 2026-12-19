package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 本人一次助手调用的完整轨迹。
 *
 * @param requestId 运行请求标识
 * @param release 发布版本，试聊为零
 * @param status RUNNING、SUCCEEDED 或 FAILED
 * @param elapsedMs 运行耗时毫秒
 * @param spans 按开始顺序排列的执行段，旧记录或运行中为空列表
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentTraceDTO(String requestId, long release, String status, long elapsedMs, List<AgentSpanDTO> spans) {

	/**
	 * 在交付时固定列表，避免后续更新影响历史数据。
	 */
	public AgentTraceDTO {
		spans = List.copyOf(spans);
	}

	@Override
	public String toString() {
		return "AgentTraceDTO[redacted]";
	}
}
