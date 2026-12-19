package io.ontoaxis.aip.vo;

import java.time.Instant;
import io.ontoaxis.aip.dto.ExecutionSpanDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 实际调用段，已撤权的父段返回空标识
 *
 * @param id 执行段标识
 * @param parentId 上游执行段标识
 * @param kind 执行类型
 * @param resourceId 资源编号
 * @param name 资源名称
 * @param release 版本
 * @param requestId 业务请求标识
 * @param startedAt 开始时间
 * @param elapsedMs 耗时毫秒
 * @param status 状态
 * @param errorCode 受控错误码
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionSpanVO(@Schema(description = "执行段标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "上游执行段标识", requiredMode = Schema.RequiredMode.REQUIRED) String parentId,
		@Schema(description = "执行类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "资源编号", requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@Schema(description = "资源名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "业务请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "开始时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt,
		@Schema(description = "耗时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "受控错误码", requiredMode = Schema.RequiredMode.REQUIRED) String errorCode) {
	/**
	 * @param row 可见的运行数据
	 * @return 前端展示信息
	 */
	public static ExecutionSpanVO from(ExecutionSpanDTO row) {
		return new ExecutionSpanVO(row.id(), row.parentId(), row.kind(), row.resourceId(), row.name(), row.release(),
				row.requestId(), row.startedAt(), row.elapsedMs(), row.status(), row.errorCode());
	}
}
