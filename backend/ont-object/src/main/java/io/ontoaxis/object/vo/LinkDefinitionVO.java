package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.object.dto.LinkDefinitionDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.Map;

/**
 * 双向关联及端点映射。
 *
 * @param code 关联 API 名称
 * @param forwardName 从来源到目标的名称
 * @param reverseName 从目标到来源的名称
 * @param description 关联说明
 * @param sourceTypeId 来源对象类型
 * @param targetTypeId 目标对象类型
 * @param mode FOREIGN_KEY 或 DATASET
 * @param cardinality 端点基数
 * @param sourceField 来源属性或关联数据集列
 * @param targetField 目标属性或关联数据集列
 * @param datasetId 关联数据集标识，外键模式为空串
 * @param revision 数据集定义版本，外键模式为零
 * @param attributes 关联属性编码到外键端属性或数据集列的映射
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "双向关联及端点映射")
public record LinkDefinitionVO(
		@NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") @Schema(description = "关联 API 名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@NotBlank @Size(max = 100) @Schema(description = "从来源到目标的名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String forwardName,
		@NotBlank @Size(max = 100) @Schema(description = "从目标到来源的名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String reverseName,
		@NotNull @Size(max = 1000) @Schema(description = "关联说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotBlank @Size(max = 36) @Schema(description = "来源对象类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String sourceTypeId,
		@NotBlank @Size(max = 36) @Schema(description = "目标对象类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String targetTypeId,
		@NotBlank @Size(max = 16) @Schema(description = "FOREIGN_KEY 或 DATASET",
				requiredMode = Schema.RequiredMode.REQUIRED) String mode,
		@NotBlank @Size(max = 16) @Schema(description = "端点基数",
				requiredMode = Schema.RequiredMode.REQUIRED) String cardinality,
		@NotBlank @Size(max = 255) @Schema(description = "来源属性或关联数据集列",
				requiredMode = Schema.RequiredMode.REQUIRED) String sourceField,
		@NotBlank @Size(max = 255) @Schema(description = "目标属性或关联数据集列",
				requiredMode = Schema.RequiredMode.REQUIRED) String targetField,
		@NotNull @Size(max = 36) @Schema(description = "关联数据集标识，外键模式为空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String datasetId,
		@PositiveOrZero @Schema(description = "数据集定义版本，外键模式为零",
				requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@NotNull @Size(max = 32) @Schema(description = "关联属性编码到外键端属性或数据集列的映射",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> attributes) {

	/**
	 * 将业务结果转换为接口视图。
	 * @param value 关联服务返回值
	 * @return 对外视图
	 */
	public static LinkDefinitionVO from(LinkDefinitionDTO value) {
		return new LinkDefinitionVO(value.code(), value.forwardName(), value.reverseName(), value.description(),
				value.sourceTypeId(), value.targetTypeId(), value.mode(), value.cardinality(), value.sourceField(),
				value.targetField(), value.datasetId(), value.revision(), value.attributes());
	}

	/**
	 * 进入服务前保留所有明确映射字段。
	 * @return 关联定义
	 */
	public LinkDefinitionDTO toDTO() {
		return new LinkDefinitionDTO(code, forwardName, reverseName, description, sourceTypeId, targetTypeId, mode,
				cardinality, sourceField, targetField, datasetId, revision, attributes);
	}

	/**
	 * 拒绝客户端附加归属或未声明的字段。
	 * @param key 未知字段
	 * @param value 未知字段值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("关联请求包含未声明的字段");
	}
}
