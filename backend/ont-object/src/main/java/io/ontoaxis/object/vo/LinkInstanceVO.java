package io.ontoaxis.object.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.LinkInstanceDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;

/**
 * 双向关联实例与业务有效区间。
 *
 * @param id 关联实例标识
 * @param typeId 关联类型标识
 * @param sourceId 来源对象标识
 * @param targetId 目标对象标识
 * @param sourceTypeId 来源类型标识
 * @param targetTypeId 目标类型标识
 * @param sourceTitle 来源对象标题
 * @param targetTitle 目标对象标题
 * @param forwardName 正向名称
 * @param reverseName 反向名称
 * @param version 实例并发版本
 * @param release 写入时的关联类型版本
 * @param runId 建立此关系的运行
 * @param properties 关联属性
 * @param validFrom 生效时间
 * @param validTo 失效时间，可空
 * @param audit 记录审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "双向关联实例与业务有效区间")
public record LinkInstanceVO(@Schema(description = "关联实例标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "关联类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@Schema(description = "来源对象标识", requiredMode = Schema.RequiredMode.REQUIRED) String sourceId,
		@Schema(description = "目标对象标识", requiredMode = Schema.RequiredMode.REQUIRED) String targetId,
		@Schema(description = "来源类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String sourceTypeId,
		@Schema(description = "目标类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String targetTypeId,
		@Schema(description = "来源对象标题", requiredMode = Schema.RequiredMode.REQUIRED) String sourceTitle,
		@Schema(description = "目标对象标题", requiredMode = Schema.RequiredMode.REQUIRED) String targetTitle,
		@Schema(description = "正向名称", requiredMode = Schema.RequiredMode.REQUIRED) String forwardName,
		@Schema(description = "反向名称", requiredMode = Schema.RequiredMode.REQUIRED) String reverseName,
		@Schema(description = "实例并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "写入时的关联类型版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "建立此关系的运行", requiredMode = Schema.RequiredMode.REQUIRED) String runId,
		@Schema(description = "关联属性", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> properties,
		@Schema(description = "生效时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant validFrom,
		@Schema(description = "失效时间，可空", nullable = true) Instant validTo,
		@Schema(description = "记录审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * 将业务结果转换为接口视图。
	 * @param value 关联服务返回值
	 * @return 对外视图
	 */
	public static LinkInstanceVO from(LinkInstanceDTO value) {
		return new LinkInstanceVO(value.id(), value.typeId(), value.sourceId(), value.targetId(), value.sourceTypeId(),
				value.targetTypeId(), value.sourceTitle(), value.targetTitle(), value.forwardName(),
				value.reverseName(), value.version(), value.release(), value.runId(), value.properties(),
				value.validFrom(), value.validTo(), value.audit());
	}
}
