package io.ontoaxis.dataconnection.vo;

import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import io.ontoaxis.dataconnection.dto.DatabaseConnectionDTO;

/**
 * 接入表单，禁止将认证字段写入响应和日志。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据库连接参数")
public record DatabaseConnectionVO(
		@NotBlank @Size(max = 40) @Schema(description = "数据库类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String connector,
		@NotBlank @Size(max = 200) @Schema(description = "主机名或 IPv4 地址",
				requiredMode = Schema.RequiredMode.REQUIRED) String host,
		@Min(1) @Max(65535) @Schema(description = "数据库端口", requiredMode = Schema.RequiredMode.REQUIRED) int port,
		@NotNull @Size(max = 100) @Schema(description = "数据库或服务名，MySQL 可留空，填写时仅浏览指定库",
				requiredMode = Schema.RequiredMode.REQUIRED) String database,
		@NotNull @Size(max = 128) @Schema(description = "数据库账号，同一目标轮换密码或修改参数时可留空",
				requiredMode = Schema.RequiredMode.REQUIRED) String username,
		@NotNull @Size(max = 512) @Schema(description = "数据库密码，仅同一目标修改参数时可留空", format = "password",
				accessMode = Schema.AccessMode.WRITE_ONLY, requiredMode = Schema.RequiredMode.REQUIRED) String password,
		@Size(max = 16) @Schema(description = "常用或自定义的非敏感驱动参数，编辑省略时保留原参数，传空对象清除") Map<@NotBlank @Size(
				max = 64) String, @NotBlank @Size(max = 100) String> parameters) {

	/**
	 * @return 密码按原值传递，不裁剪有意义的空格。
	 */
	public DatabaseConnectionDTO toDTO() {
		return new DatabaseConnectionDTO(connector, host.strip(), port, database.strip(), username.strip(), password,
				parameters);
	}

	@Override
	public String toString() {
		return "DatabaseConnectionVO[redacted]";
	}
}
