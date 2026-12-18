package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/** 可用连接。 */
@Schema(description = "可用连接")
public record CatalogVO(@Schema(description = "连接目录", requiredMode = Schema.RequiredMode.REQUIRED) String catalog,
		@Schema(description = "连接类型", requiredMode = Schema.RequiredMode.REQUIRED) String connector,
		@Schema(description = "源地址", requiredMode = Schema.RequiredMode.REQUIRED) String address,
		@Schema(description = "认证引用", requiredMode = Schema.RequiredMode.REQUIRED) String credentialRef) {
}
