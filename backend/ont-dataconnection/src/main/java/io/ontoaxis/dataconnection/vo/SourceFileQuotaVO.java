package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/** 本人的存储使用情况。 */
@Schema(description = "接入文件配额")
public record SourceFileQuotaVO(
		@Schema(description = "存储已配置", requiredMode = Schema.RequiredMode.REQUIRED) boolean available,
		@Schema(description = "单文件上限", requiredMode = Schema.RequiredMode.REQUIRED) long limit,
		@Schema(description = "总配额", requiredMode = Schema.RequiredMode.REQUIRED) long quota,
		@Schema(description = "已占字节", requiredMode = Schema.RequiredMode.REQUIRED) long used) {
}
