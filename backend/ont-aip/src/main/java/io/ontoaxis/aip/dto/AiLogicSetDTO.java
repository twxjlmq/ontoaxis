package io.ontoaxis.aip.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 绑定到函数入参的已保存集合。
 *
 * @param id 对象集合标识
 * @param version 已保存集合版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "固定集合引用")
public record AiLogicSetDTO(@Schema(description = "对象集合标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "已保存集合版本", requiredMode = Schema.RequiredMode.REQUIRED) long version) {

}
