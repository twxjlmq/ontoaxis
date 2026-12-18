package io.ontoaxis.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 目录变更条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "目录变更条件")
public record DatasetChangeVO(
		@Schema(description = "目录并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version) {
}
