package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/** 登记数据源。 */
@Schema(description = "登记数据源")
public record CreateDataSourceVO(
		@NotBlank @Size(max = 80) @Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Valid @Schema(description = "数据库连接，与文档或接口二选一") DatabaseConnectionVO connection,
		@Valid @Schema(description = "文档或接口连接") ResourceConnectionVO resource,
		@NotBlank @Size(max = 300) @Schema(description = "用途",
				requiredMode = Schema.RequiredMode.REQUIRED) String purpose) {
}
