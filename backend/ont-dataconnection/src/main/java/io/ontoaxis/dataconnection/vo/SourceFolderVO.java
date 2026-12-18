package io.ontoaxis.dataconnection.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.SourceFolderDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 个人接入目录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "文件逻辑目录")
public record SourceFolderVO(@Schema(description = "目录标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "父级标识，根目录为空", nullable = true) String parentId,
		@Schema(description = "目录名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {
	/**
	 * @return 目录的展示信息
	 */
	public static SourceFolderVO fromDTO(SourceFolderDTO data) {
		return new SourceFolderVO(data.id(), data.parentId(), data.name(), data.version(), data.audit());
	}
}
