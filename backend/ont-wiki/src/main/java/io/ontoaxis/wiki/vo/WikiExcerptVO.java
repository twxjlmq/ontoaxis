package io.ontoaxis.wiki.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 授权来源摘录。
 *
 * @param excerpt 用于提炼的摘录
 * @param version 来源版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "授权来源摘录")
public record WikiExcerptVO(
		@Schema(description = "用于提炼的摘录", requiredMode = Schema.RequiredMode.REQUIRED) String excerpt,
		@Schema(description = "来源版本", requiredMode = Schema.RequiredMode.REQUIRED) long version) {

	@Override
	public String toString() {
		return "WikiExcerptVO[redacted]";
	}
}
