package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/** 源对象。 */
@Schema(description = "源对象")
public record SourceMetadataVO(@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "字段类型", requiredMode = Schema.RequiredMode.REQUIRED) String type) {
}
