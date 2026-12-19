package io.ontoaxis.object.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.ObjectSetSummaryDTO;
import io.ontoaxis.object.enums.ObjectSetKind;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象集合目录条目。
 *
 * @param id 集合标识
 * @param typeId 对象类型标识
 * @param name 集合名称
 * @param description 集合说明
 * @param kind 集合种类
 * @param version 版本
 * @param audit 创建与修改记录
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象集合目录条目")
public record ObjectSetSummaryVO(@Schema(description = "集合标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "对象类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@Schema(description = "集合名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "集合说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "集合种类", implementation = ObjectSetKind.class,
				requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "集合版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "创建与修改记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param value 目录摘要
	 * @return 接口视图
	 */
	public static ObjectSetSummaryVO from(ObjectSetSummaryDTO value) {
		return new ObjectSetSummaryVO(value.id(), value.typeId(), value.name(), value.description(), value.kind(),
				value.version(), value.audit());
	}
}
