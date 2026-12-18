package io.ontoaxis.dataconnection.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import io.ontoaxis.dataconnection.dto.SaveApiEndpointDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 新增或修改接口。
 *
 * @param name 接口名称
 * @param method GET 或 POST
 * @param path 来源地址下的相对路径，空串表示来源本身
 * @param rules 请求参数和提取规则
 * @param enabled 是否启用
 * @param sourceVersion 预期数据源版本
 * @param version 修改时必填的接口配置版本，新建时省略
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "新增或修改接口")
public record SaveApiEndpointVO(
		@Schema(description = "接口名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "GET 或 POST", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull String method,
		@Schema(description = "来源地址下的相对路径，空串表示来源本身",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 512) String path,
		@Schema(description = "请求参数和提取规则",
				requiredMode = Schema.RequiredMode.REQUIRED) @Valid @NotNull ApiEndpointRulesVO rules,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@Schema(description = "预期数据源版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @PositiveOrZero @NotNull Long sourceVersion,
		@Schema(description = "修改时必填的接口配置版本，新建时省略", nullable = true) @PositiveOrZero Long version) {
	/**
	 * 校验后的写入参数。
	 * @return 领域命令
	 */
	public SaveApiEndpointDTO toDTO() {
		return new SaveApiEndpointDTO(name, method, path, rules.toDTO(), enabled, sourceVersion, version);
	}
}
