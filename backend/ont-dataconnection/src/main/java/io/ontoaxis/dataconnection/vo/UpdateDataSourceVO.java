package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 编辑数据源。 */
@Schema(description = "编辑数据源")
public record UpdateDataSourceVO(
		@NotBlank @Size(max = 80) @Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotBlank @Size(max = 300) @Schema(description = "用途",
				requiredMode = Schema.RequiredMode.REQUIRED) String purpose,
		@NotNull @PositiveOrZero @Schema(description = "版本", requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@Valid @Schema(description = "替换连接参数，省略时只修改基础信息") DatabaseConnectionVO connection,
		@Valid @Schema(description = "替换文档或接口连接") ResourceConnectionVO resource) {
}
