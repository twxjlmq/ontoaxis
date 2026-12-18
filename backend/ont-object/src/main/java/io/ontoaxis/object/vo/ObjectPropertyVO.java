package io.ontoaxis.object.vo;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.enums.ObjectPropertyDisplay;
import io.ontoaxis.object.enums.ObjectPropertySource;
import io.ontoaxis.object.enums.ObjectPropertyType;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象属性定义及来源。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象属性定义及来源")
public record ObjectPropertyVO(
		@NotNull @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") @Schema(description = "属性 API 名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@NotBlank @Size(max = 100) @Schema(description = "属性名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @EnumValue(enumClass = ObjectPropertyType.class) @Schema(description = "属性类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = ObjectPropertyType.class) String type,
		@Schema(description = "是否必填", requiredMode = Schema.RequiredMode.REQUIRED) boolean required,
		@NotNull @Size(max = 100) @Schema(description = "枚举候选值",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 128) String> options,
		@NotNull @Size(max = 512) @Schema(description = "默认值文本，空串表示未设置",
				requiredMode = Schema.RequiredMode.REQUIRED) String defaultValue,
		@PositiveOrZero @Schema(description = "小数总精度", requiredMode = Schema.RequiredMode.REQUIRED) int precision,
		@PositiveOrZero @Schema(description = "小数位数", requiredMode = Schema.RequiredMode.REQUIRED) int scale,
		@NotNull @Size(max = 40) @Schema(description = "单位", requiredMode = Schema.RequiredMode.REQUIRED) String unit,
		@NotNull @Size(max = 1000) @Schema(description = "属性说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @EnumValue(enumClass = ObjectPropertyDisplay.class) @Schema(description = "展示方式",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = ObjectPropertyDisplay.class) String display,
		@Schema(description = "是否声明查询索引", requiredMode = Schema.RequiredMode.REQUIRED) boolean indexed,
		@NotNull @EnumValue(enumClass = ObjectPropertySource.class) @Schema(description = "属性来源",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = ObjectPropertySource.class) String source,
		@NotNull @Size(max = 128) @Schema(description = "数据集字段名，非来源属性留空",
				requiredMode = Schema.RequiredMode.REQUIRED) String field,
		@NotNull @Size(max = 36) @Schema(description = "受控引用目标类型标识，非引用属性留空",
				requiredMode = Schema.RequiredMode.REQUIRED) String referenceTypeId) {

	/** 将业务定义转换为对外视图。 */
	public static ObjectPropertyVO from(ObjectPropertyDTO value) {
		return new ObjectPropertyVO(value.code(), value.name(), value.type(), value.required(), value.options(),
				value.defaultValue(), value.precision(), value.scale(), value.unit(), value.description(),
				value.display(), value.indexed(), value.source(), value.field(), value.referenceTypeId());
	}

	/** 输入形状校验后转换为内部定义。 */
	public ObjectPropertyDTO toDTO() {
		return new ObjectPropertyDTO(this.code, this.name, this.type, this.required, this.options, this.defaultValue,
				this.precision, this.scale, this.unit, this.description, this.display, this.indexed, this.source,
				this.field, this.referenceTypeId);
	}

	/** 拒绝未声明的属性定义字段，防止未知配置被静默忽略。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("属性定义含有不支持的字段");
	}

}
