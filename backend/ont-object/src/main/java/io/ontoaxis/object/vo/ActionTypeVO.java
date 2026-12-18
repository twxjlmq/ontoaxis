package io.ontoaxis.object.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.ActionTypeDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 动作类型版本。
 *
 * @param id 动作类型标识
 * @param version 版本
 * @param typeName 适用对象类型名称
 * @param definition 动作定义
 * @param audit 创建和更新记录
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "动作类型版本")
public record ActionTypeVO(@Schema(description = "动作类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "适用对象类型名称", requiredMode = Schema.RequiredMode.REQUIRED) String typeName,
		@Schema(description = "动作定义", requiredMode = Schema.RequiredMode.REQUIRED) ActionDefinitionVO definition,
		@Schema(description = "创建和更新记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param value 动作服务返回的结果
	 * @return 接口视图
	 */
	public static ActionTypeVO from(ActionTypeDTO value) {
		return new ActionTypeVO(value.id(), value.version(), value.typeName(),
				value.definition() == null ? null : ActionDefinitionVO.from(value.definition()), value.audit());
	}
}
