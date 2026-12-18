package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.ontoaxis.basic.dto.DictionaryCommandDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 直接下级变更。
 *
 * @param code 稳定字典编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param id 已有选项标识，新增为空
 * @param remark 备注
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "直接下级变更")
public record SaveDictionaryChildVO(
		@Schema(description = "稳定字典编码", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Pattern(
				regexp = "[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}") String code,
		@Schema(description = "字典名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@Schema(description = "显示顺序",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(0) @Max(100000) Integer sortOrder,
		@Schema(description = "已有选项标识，新增为空", nullable = true) @Size(max = 50) String id,
		@Schema(description = "备注", nullable = true) @Size(max = 500) String remark) {
	/**
	 * @return 仅包含本级字段的选项
	 */
	public DictionaryCommandDTO.Child toDTO() {
		return new DictionaryCommandDTO.Child(id, code, name, enabled, sortOrder, remark);
	}
}
