package io.ontoaxis.system.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.ontoaxis.system.dto.OperationTypeCommandDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 提供操作类型新增或完整更新命令，版本仅更新时必需。
 *
 * @param code 稳定语义编码，更新不能改变
 * @param name 最多80字名称
 * @param description 最多500字，可为空字符串
 * @param enabled 是否允许新增引用
 * @param sortOrder 零至十万排序值
 * @param version 更新预期版本，创建可空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "提供操作类型新增或完整更新命令，版本仅更新时必需。")
public record SaveOperationTypeVO(
		@Schema(description = "稳定语义编码，更新不能改变", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Pattern(
				regexp = "[a-z][a-z0-9_-]{0,63}") String code,
		@Schema(description = "最多80字名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "最多500字，可传空字符串但不能省略或传null",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 500) String description,
		@Schema(description = "是否允许新增引用", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@Schema(description = "零至十万排序值",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(0) @Max(100000) Integer sortOrder,
		@Schema(description = "更新预期版本，创建可空", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @PositiveOrZero Integer version) {

	/**
	 * 转换为服务层传输对象，不携带HTTP绑定职责。
	 * @return 保持字段语义的业务输入
	 */
	public OperationTypeCommandDTO toDTO() {
		return new OperationTypeCommandDTO(code, name, description, enabled, sortOrder, version);
	}
}
