package io.ontoaxis.object.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.object.dto.ObjectSetSummaryDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.enums.ObjectSetKind;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 保存对象集合的输入。
 *
 * @param typeId 绑定类型
 * @param name 集合名称
 * @param description 集合说明
 * @param kind 集合种类
 * @param version 预期版本
 * @param query 动态条件
 * @param ids 固定成员
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存对象集合")
public record SaveObjectSetVO(
		@NotBlank @Size(max = 36) @Schema(description = "对象类型标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@NotBlank @Size(max = 120) @Schema(description = "集合名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 500) @Schema(description = "集合说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @EnumValue(enumClass = ObjectSetKind.class) @Schema(description = "集合种类",
				implementation = ObjectSetKind.class, requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@PositiveOrZero @Schema(description = "预期版本，新建传零", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@NotNull @Valid @Schema(description = "动态集合筛选，固定集合传空查询",
				requiredMode = Schema.RequiredMode.REQUIRED) ObjectQueryVO query,
		@NotNull @Size(max = 200) @Schema(description = "固定成员标识，动态集合传空数组",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 36) String> ids) {

	/**
	 * @param id 待修改集合，新建传空串
	 * @return 不含身份信息的提交内容
	 */
	public SavedObjectSetDTO toDTO(String id) {
		return new SavedObjectSetDTO(
				new ObjectSetSummaryDTO(id, typeId, name.strip(), description, kind, version, null), query.toDTO(),
				ids);
	}

	/**
	 * @param key 未声明字段
	 * @param value 未知值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("对象集合包含未声明的字段");
	}
}
