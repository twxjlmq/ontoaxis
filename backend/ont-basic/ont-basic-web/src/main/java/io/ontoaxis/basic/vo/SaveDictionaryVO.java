package io.ontoaxis.basic.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.ontoaxis.basic.dto.DictionaryCommandDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 新增或整体保存字典。
 *
 * @param code 稳定字典编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param items 完整选项集合
 * @param version 更新时必须携带的版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "新增或整体保存字典")
public record SaveDictionaryVO(
		@Schema(description = "稳定字典编码", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Pattern(
				regexp = "[a-z][a-z0-9_-]{0,63}") String code,
		@Schema(description = "字典名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@Schema(description = "显示顺序",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(0) @Max(100000) Integer sortOrder,
		@Schema(description = "完整选项集合", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(
				max = 200) List<@NotNull @Valid SaveDictionaryItemVO> items,
		@Schema(description = "更新时必须携带的版本", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @PositiveOrZero Integer version) {
	/**
	 * @return 校验后的业务输入
	 */
	public DictionaryCommandDTO toDTO() {
		return new DictionaryCommandDTO(code, name, enabled, sortOrder,
				items.stream().map(SaveDictionaryItemVO::toDTO).toList(), version);
	}
}
