package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.ontoaxis.basic.dto.DictionaryItemDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 编辑选项的输入。
 *
 * @param id 已有字典项标识，新增不传
 * @param code 稳定选项编码
 * @param name 选项名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param parentCode 上级选项编码，空值表示一级选项
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "编辑选项的输入")
public record SaveDictionaryItemVO(
		@Schema(description = "已有字典项标识，新增不传", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @Size(max = 50) String id,
		@Schema(description = "稳定选项编码", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Pattern(
				regexp = "[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}") String code,
		@Schema(description = "选项名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@Schema(description = "显示顺序",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(0) @Max(100000) Integer sortOrder,
		@Schema(description = "上级选项编码，一级选项为空", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @Size(max = 64) String parentCode) {
	/**
	 * @return 校验后的业务输入
	 */
	public DictionaryItemDTO toDTO() {
		return new DictionaryItemDTO(id, code, name, enabled, sortOrder, parentCode);
	}
}
