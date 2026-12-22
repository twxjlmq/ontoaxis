package io.ontoaxis.object.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.enums.ObjectTypeStatus;
import io.ontoaxis.object.enums.ObjectTypeVisibility;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象类型目录摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象类型目录摘要")
public record ObjectTypeSummaryVO(@Schema(description = "类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "对象类型 API 名称", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "类型名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "类型说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "负责人显示名", requiredMode = Schema.RequiredMode.REQUIRED) String owner,
		@Schema(description = "并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "当前生效版本", requiredMode = Schema.RequiredMode.REQUIRED) long publishedVersion,
		@Schema(description = "类型状态", requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = ObjectTypeStatus.class) String status,
		@Schema(description = "展示级别", requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = ObjectTypeVisibility.class) String visibility,
		@Schema(description = "图标名", requiredMode = Schema.RequiredMode.REQUIRED) String icon,
		@Schema(description = "图标颜色", requiredMode = Schema.RequiredMode.REQUIRED) String color,
		@Schema(description = "是否正在执行全量或增量同步", requiredMode = Schema.RequiredMode.REQUIRED) boolean syncing,
		@Schema(description = "记录审计信息", nullable = true) RecordAuditDTO audit) {

	/** 将业务定义转换为对外视图。 */
	public static ObjectTypeSummaryVO from(ObjectTypeSummaryDTO value) {
		return new ObjectTypeSummaryVO(value.id(), value.code(), value.name(), value.description(), value.owner(),
				value.version(), value.publishedVersion(), value.status(), value.visibility(), value.icon(),
				value.color(), value.syncing(), value.audit());
	}

}
