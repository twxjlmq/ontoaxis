package io.ontoaxis.object.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 动作执行记录。
 *
 * @param id 请求标识
 * @param actionId 动作类型标识
 * @param name 发起时的动作名称
 * @param version 发起时的动作版本
 * @param status 执行状态
 * @param message 执行结论或失败原因
 * @param result 仅成功时返回变更结果
 * @param audit 创建和更新记录
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "动作执行记录")
public record ActionRunVO(@Schema(description = "请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "动作类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String actionId,
		@Schema(description = "发起时的动作名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "发起时的动作版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "执行状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "执行结论或失败原因", requiredMode = Schema.RequiredMode.REQUIRED) String message,
		@Schema(description = "仅成功时返回变更结果", nullable = true) ActionResultVO result,
		@Schema(description = "创建和更新记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param value 动作服务返回的结果
	 * @return 接口视图
	 */
	public static ActionRunVO from(ActionRunDTO value) {
		return new ActionRunVO(value.id(), value.actionId(), value.name(), value.version(), value.status(),
				value.message(), value.result() == null ? null : ActionResultVO.from(value.result()), value.audit());
	}
}
