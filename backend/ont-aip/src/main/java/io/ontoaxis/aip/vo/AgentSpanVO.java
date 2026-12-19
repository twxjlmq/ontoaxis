package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 助手单个执行段，仅保留受控摘要。
 *
 * @param id 本次请求内的段序号，从一开始
 * @param parentId 父段序号，根段为零
 * @param kind 执行阶段或已配置工具类型
 * @param name 操作名称，不含参数值
 * @param startMs 相对本次运行起点的毫秒偏移
 * @param elapsedMs 本段耗时毫秒，含所有子段
 * @param status SUCCEEDED 或 FAILED
 * @param errorCode 受控失败码，成功时为空字符串
 * @param inputs 输入形参名，不含取值
 * @param output 输出类型、计数或执行结论，不含正文
 * @param page 命中的 PDF 页码，零表示无页码
 * @param inputTokens 提供商报告的输入 Token 数，未报告为空
 * @param outputTokens 提供商报告的输出 Token 数，未报告为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "助手单个执行段，仅保留受控摘要")
public record AgentSpanVO(@Schema(description = "本次请求内的段序号，从一开始", requiredMode = Schema.RequiredMode.REQUIRED) int id,
		@Schema(description = "父段序号，根段为零", requiredMode = Schema.RequiredMode.REQUIRED) int parentId,
		@Schema(description = "执行阶段或已配置工具类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "操作名称，不含参数值", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "相对本次运行起点的毫秒偏移", requiredMode = Schema.RequiredMode.REQUIRED) long startMs,
		@Schema(description = "本段耗时毫秒，含所有子段", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "SUCCEEDED 或 FAILED", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "受控失败码，成功时为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String errorCode,
		@Schema(description = "输入形参名，不含取值", requiredMode = Schema.RequiredMode.REQUIRED) List<String> inputs,
		@Schema(description = "输出类型、计数或执行结论，不含正文", requiredMode = Schema.RequiredMode.REQUIRED) String output,
		@Schema(description = "命中的 PDF 页码，零表示无页码", requiredMode = Schema.RequiredMode.REQUIRED) int page,
		@Schema(description = "提供商报告的输入 Token 数，未报告为空", nullable = true,
				requiredMode = Schema.RequiredMode.REQUIRED) Integer inputTokens,
		@Schema(description = "提供商报告的输出 Token 数，未报告为空", nullable = true,
				requiredMode = Schema.RequiredMode.REQUIRED) Integer outputTokens) {

	/**
	 * 转换执行轨迹的展示字段。
	 * @param item 已授权的执行数据
	 * @return 响应视图
	 */
	public static AgentSpanVO from(AgentSpanDTO item) {
		return new AgentSpanVO(item.id(), item.parentId(), item.kind(), item.name(), item.startMs(), item.elapsedMs(),
				item.status(), item.errorCode(), item.inputs(), item.output(), item.page(), item.inputTokens(),
				item.outputTokens());
	}

	@Override
	public String toString() {
		return "AgentSpanVO[redacted]";
	}
}
