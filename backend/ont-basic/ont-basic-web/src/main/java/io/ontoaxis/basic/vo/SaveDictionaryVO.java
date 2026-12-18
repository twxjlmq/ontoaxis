package io.ontoaxis.basic.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.ontoaxis.basic.dto.DictionaryCommandDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 新增或修改字典节点。
 *
 * @param code 稳定字典编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param parentId 上级节点，根字典为空
 * @param remark 备注
 * @param children 直接下级增量，省略不影响现有选项
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "新增或修改字典节点")
public record SaveDictionaryVO(
		@Schema(description = "稳定字典编码", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Pattern(
				regexp = "[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}") String code,
		@Schema(description = "字典名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "是否启用", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean enabled,
		@Schema(description = "显示顺序",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(0) @Max(100000) Integer sortOrder,
		@Schema(description = "上级标识，根节点为空", nullable = true) String parentId,
		@Schema(description = "备注", nullable = true) @Size(max = 500) String remark,
		@Schema(description = "新增或修改的直接下级，省略不删除") @Size(
				max = DictionaryCommandDTO.MAX_CHANGES) List<@NotNull @Valid SaveDictionaryChildVO> children) {

	/**
	 * @return 编辑时是否还需新增权限
	 */
	public boolean addsChildren() {
		return children != null && children.stream().anyMatch(child -> child.id() == null);
	}

	/**
	 * @return 校验后的业务输入
	 */
	public DictionaryCommandDTO toDTO() {
		return new DictionaryCommandDTO(code, name, enabled, sortOrder, parentId, remark,
				children == null ? List.of() : children.stream().map(SaveDictionaryChildVO::toDTO).toList());
	}
}
