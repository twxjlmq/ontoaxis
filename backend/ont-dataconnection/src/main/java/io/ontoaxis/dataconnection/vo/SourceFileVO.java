package io.ontoaxis.dataconnection.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.SourceFileDTO;
import io.ontoaxis.dataconnection.entity.SourceFileState;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 接入文件的公开摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "接入原件")
public record SourceFileVO(@Schema(description = "资源标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "文件名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "上传时的文件名", requiredMode = Schema.RequiredMode.REQUIRED) String originalName,
		@Schema(description = "所属目录，根目录为空", nullable = true) String folderId,
		@Schema(description = "字节数", requiredMode = Schema.RequiredMode.REQUIRED) long size,
		@Schema(description = "内容摘要", nullable = true) String sha256,
		@Schema(description = "原件状态", requiredMode = Schema.RequiredMode.REQUIRED) SourceFileState state,
		@Schema(description = "版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "允许移除", requiredMode = Schema.RequiredMode.REQUIRED) boolean removable,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {
	/** 转换隔离区摘要，不暴露存储键。 */
	public static SourceFileVO fromDTO(SourceFileDTO value) {
		return new SourceFileVO(value.id(), value.name(), value.originalName(), value.folderId(), value.size(),
				value.sha256(), value.state(), value.version(), value.removable(), value.audit());
	}
}
