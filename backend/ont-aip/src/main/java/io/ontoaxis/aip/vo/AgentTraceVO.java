package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.AgentTraceDTO;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "本人一次助手调用的完整轨迹")
public record AgentTraceVO(
		@Schema(description = "运行请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "发布版本，试聊为零", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "RUNNING、SUCCEEDED 或 FAILED", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "运行耗时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "按开始顺序排列的执行段，旧记录或运行中为空列表",
				requiredMode = Schema.RequiredMode.REQUIRED) List<AgentSpanVO> spans) {

	/**
	 * 转换执行轨迹的展示字段。
	 * @param item 已授权的执行数据
	 * @return 响应视图
	 */
	public static AgentTraceVO from(AgentTraceDTO item) {
		return new AgentTraceVO(item.requestId(), item.release(), item.status(), item.elapsedMs(),
				item.spans().stream().map(AgentSpanVO::from).toList());
	}

	@Override
	public String toString() {
		return "AgentTraceVO[redacted]";
	}
}
