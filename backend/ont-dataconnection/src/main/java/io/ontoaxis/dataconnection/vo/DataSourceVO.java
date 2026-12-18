package io.ontoaxis.dataconnection.vo;

import java.util.Map;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.DataSourceDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/** 数据源摘要。 */
@Schema(description = "数据源摘要")
public record DataSourceVO(@Schema(description = "标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "连接目录", requiredMode = Schema.RequiredMode.REQUIRED) String catalog,
		@Schema(description = "来源类型", requiredMode = Schema.RequiredMode.REQUIRED) String connector,
		@Schema(description = "来源地址或文件名", requiredMode = Schema.RequiredMode.REQUIRED) String address,
		@Schema(description = "文档原件标识，其他来源为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String documentId,
		@Schema(description = "授权方式，不包含凭据",
				requiredMode = Schema.RequiredMode.REQUIRED) io.ontoaxis.dataconnection.entity.RemoteAuthType authType,
		@Schema(description = "是否绑定应用管理的动态目录", requiredMode = Schema.RequiredMode.REQUIRED) boolean dynamic,
		@Schema(description = "连接参数", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> parameters,
		@Schema(description = "用途", requiredMode = Schema.RequiredMode.REQUIRED) String purpose,
		@Schema(description = "负责人", requiredMode = Schema.RequiredMode.REQUIRED) String owner,
		@Schema(description = "已启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {
	/** 从业务层投影生成摘要。 */
	public static DataSourceVO fromDTO(DataSourceDTO row) {
		return new DataSourceVO(row.id(), row.name(), row.catalog(), row.connector(), row.address(), row.documentId(),
				row.authType(), row.dynamic(), row.parameters(), row.purpose(), row.owner(), row.enabled(),
				row.version(), row.audit());
	}
}
