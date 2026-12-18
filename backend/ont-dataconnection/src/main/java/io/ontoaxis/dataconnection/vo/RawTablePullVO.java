package io.ontoaxis.dataconnection.vo;

import io.ontoaxis.dataconnection.dto.RawTablePullDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 原始表拉取或同步请求。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "原始表拉取或同步请求")
public record RawTablePullVO(
		@NotBlank @Size(max = 256) @Schema(description = "库或模式",
				requiredMode = Schema.RequiredMode.REQUIRED) String schemaName,
		@NotBlank @Size(max = 256) @Schema(description = "表名",
				requiredMode = Schema.RequiredMode.REQUIRED) String tableName,
		@NotNull @PositiveOrZero @Schema(description = "数据源版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long sourceVersion,
		@Size(max = 50) @Schema(description = "重新同步时提供登记标识") String id,
		@PositiveOrZero @Schema(description = "重新同步时提供登记版本") Long version) {

	/**
	 * @return 保留源端标识符的原始大小写和空格
	 */
	public RawTablePullDTO toDTO() {
		return new RawTablePullDTO(schemaName, tableName, sourceVersion, id, version);
	}
}
