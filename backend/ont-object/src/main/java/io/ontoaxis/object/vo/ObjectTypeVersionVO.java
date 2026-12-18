package io.ontoaxis.object.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.ObjectTypeVersionDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 不可变对象类型版本摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "不可变对象类型版本摘要")
public record ObjectTypeVersionVO(
		@Schema(description = "类型保存版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "保存时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant publishedAt,
		@Schema(description = "保存时绑定的数据集标识，空串表示无绑定", requiredMode = Schema.RequiredMode.REQUIRED) String datasetId,
		@Schema(description = "固定数据集定义版本，零表示无绑定", requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@Schema(description = "记录审计信息", nullable = true) RecordAuditDTO audit) {

	/** 将业务定义转换为对外视图。 */
	public static ObjectTypeVersionVO from(ObjectTypeVersionDTO value) {
		return new ObjectTypeVersionVO(value.release(), value.publishedAt(), value.datasetId(), value.revision(),
				value.audit());
	}

}
