package io.ontoaxis.dataconnection.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 接入向导中的来源类型及表单设置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据源类型和连接字段")
public record DataSourceTypeVO(
		@Schema(description = "连接器标识", requiredMode = Schema.RequiredMode.REQUIRED) String connector,
		@Schema(description = "类型名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "类型分组", requiredMode = Schema.RequiredMode.REQUIRED) String category,
		@Schema(description = "默认端口", requiredMode = Schema.RequiredMode.REQUIRED) int defaultPort,
		@Schema(description = "数据库字段标题，空字符串表示不需要", requiredMode = Schema.RequiredMode.REQUIRED) String databaseLabel,
		@Schema(description = "当前数据库的常用连接参数建议，允许另填自定义参数",
				requiredMode = Schema.RequiredMode.REQUIRED) List<ConnectionParameterVO> parameters) {
}
