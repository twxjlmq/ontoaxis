package io.ontoaxis.app.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 上游资源及消费版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "上游资源及消费版本")
public record LineageInputVO(@Schema(description = "上游类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "上游标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "引用版本，零表示跟随当前", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "依赖用途", requiredMode = Schema.RequiredMode.REQUIRED) String label,
		@Schema(description = "可确认使用的上游属性") List<String> properties) {
}
