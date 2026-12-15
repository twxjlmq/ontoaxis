package io.ontoaxis.basic.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 外部只读选项。
 *
 * @param code 编码
 * @param name 名称
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "外部只读选项")
public record IntegrationOptionVO(@Schema(description = "编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name) {

}
