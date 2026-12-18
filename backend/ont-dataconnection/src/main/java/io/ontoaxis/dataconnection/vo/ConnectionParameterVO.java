package io.ontoaxis.dataconnection.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 连接参数名称、值提示和可选枚举项。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "可配置的连接参数")
public record ConnectionParameterVO(
		@Schema(description = "参数名", requiredMode = Schema.RequiredMode.REQUIRED) String key,
		@Schema(description = "中文说明", requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@Schema(description = "示例值", requiredMode = Schema.RequiredMode.REQUIRED) String example,
		@Schema(description = "可选值，空数组表示手工输入", requiredMode = Schema.RequiredMode.REQUIRED) List<String> choices) {
}
