package io.ontoaxis.object.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.enums.ObjectTypeStatus;
import io.ontoaxis.object.enums.ObjectTypeVisibility;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象类型工作定义及固定版本映射。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象类型工作定义及固定版本映射")
public record ObjectTypeDefinitionVO(
		@NotNull @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") @Schema(description = "对象类型 API 名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@NotBlank @Size(max = 100) @Schema(description = "类型英文名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 1000) @Schema(description = "类型说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @Size(max = 64) @Schema(description = "标题属性 API 名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String titleProperty,
		@NotNull @Size(min = 1, max = 1) @Schema(description = "唯一业务标识属性 API 名称",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 64) String> identity,
		@NotNull @Size(max = 36) @Schema(description = "绑定的数据集标识，空串表示无绑定",
				requiredMode = Schema.RequiredMode.REQUIRED) String datasetId,
		@PositiveOrZero @Schema(description = "固定数据集定义版本，零表示无绑定",
				requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@NotNull @Size(max = 100) @Schema(description = "有序属性定义",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid ObjectPropertyVO> properties,
		@NotNull @EnumValue(enumClass = ObjectTypeStatus.class) @Schema(description = "类型状态",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = ObjectTypeStatus.class) String status,
		@NotNull @EnumValue(enumClass = ObjectTypeVisibility.class) @Schema(description = "展示级别",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = ObjectTypeVisibility.class) String visibility,
		@NotNull @Size(max = 100) @Schema(description = "类型显示名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String pluralName,
		@NotNull @Size(max = 80) @Pattern(regexp = "(?:lucide:[a-z0-9-]+)?") @Schema(description = "图标名",
				requiredMode = Schema.RequiredMode.REQUIRED) String icon,
		@NotNull @Pattern(regexp = "(?:#[0-9A-Fa-f]{6})?") @Schema(description = "图标颜色",
				requiredMode = Schema.RequiredMode.REQUIRED) String color,
		@NotNull @Size(max = 1000) @Schema(description = "弃用原因",
				requiredMode = Schema.RequiredMode.REQUIRED) String deprecationReason,
		@NotNull @Size(max = 10) @Schema(description = "计划停用日期",
				requiredMode = Schema.RequiredMode.REQUIRED) String deprecationDate,
		@NotNull @Size(max = 36) @Schema(description = "替代类型标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String replacementId) {

	/** 将业务定义转换为对外视图。 */
	public static ObjectTypeDefinitionVO from(ObjectTypeDefinitionDTO value) {
		return new ObjectTypeDefinitionVO(value.code(), value.name(), value.description(), value.titleProperty(),
				value.identity(), value.datasetId(), value.revision(),
				value.properties().stream().map(ObjectPropertyVO::from).toList(), value.status(), value.visibility(),
				value.pluralName(), value.icon(), value.color(), value.deprecationReason(), value.deprecationDate(),
				value.replacementId());
	}

	/** 输入形状校验后转换为内部定义。 */
	public ObjectTypeDefinitionDTO toDTO() {
		return new ObjectTypeDefinitionDTO(this.code, this.name, this.description, this.titleProperty, this.identity,
				this.datasetId, this.revision, this.properties.stream().map(ObjectPropertyVO::toDTO).toList(),
				this.status, this.visibility, this.pluralName, this.icon, this.color, this.deprecationReason,
				this.deprecationDate, this.replacementId);
	}

	/** 拒绝未声明的对象类型定义字段，防止未知配置被静默忽略。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("对象类型定义含有不支持的字段");
	}

}
