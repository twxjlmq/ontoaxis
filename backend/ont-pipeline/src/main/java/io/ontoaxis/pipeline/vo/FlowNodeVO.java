package io.ontoaxis.pipeline.vo;

import java.util.List;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;

/**
 * 清洗图节点，输入顺序决定左右表。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "清洗图节点，输入顺序决定左右表")
public record FlowNodeVO(
		@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") @Schema(description = "画布唯一节点标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@NotBlank @Size(max = 32) @Schema(description = "规则类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "画布横坐标", requiredMode = Schema.RequiredMode.REQUIRED) double x,
		@Schema(description = "画布纵坐标", requiredMode = Schema.RequiredMode.REQUIRED) double y,
		@NotNull @Size(max = 4) @Schema(description = "输入节点列表",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Size(max = 128) String> inputs,
		@Size(max = 50) @Schema(description = "来源标识") String sourceId,
		@Size(max = 50) @Schema(description = "原始表标识") String tableId,
		@Size(max = 512) @Schema(description = "所选原始表的展示名称") String tableLabel,
		@Size(max = 50) @Schema(description = "选择的列") List<@NotNull @Size(max = 128) String> fields,
		@Size(max = 128) @Schema(description = "规则字段") String field,
		@Size(max = 128) @Schema(description = "输出名或前缀") String target,
		@Size(max = 32) @Schema(description = "选定的操作符") String operator,
		@Size(max = 256) @Schema(description = "常量或处置策略") String value,
		@Size(max = 128) @Schema(description = "关联或计算字段") String other,
		@Size(max = 10) @Schema(description = "分组或去重键") List<@NotNull @Size(max = 128) String> keys,
		@Valid @Size(max = 50) @Schema(
				description = "状态映射、关联键对或有序输出字段，输出节点未配置时沿用上游全部字段") List<@NotNull FlowMappingVO> mapping,
		@Size(max = 512) @Schema(description = "画布显示名称") String label,
		@Valid @Size(max = 32) @Schema(description = "有序转换步骤或拆分条件") List<@NotNull FlowStepVO> steps,
		@Size(max = 50) @Schema(description = "关联保留的右表列") List<@NotNull @Size(max = 128) String> rightFields,
		@Valid @Size(max = 16) @Schema(description = "图内可共享的参数") List<@NotNull FlowParameterVO> parameters,
		@Valid @Schema(description = "模型配置") FlowLlmVO llm) {
	/**
	 * @return 经入口验证的规则参数
	 */
	public FlowNodeDTO toDTO() {
		return new FlowNodeDTO(id, kind, x, y, inputs, sourceId, tableId, tableLabel, fields, field, target, operator,
				value, other, keys, mapping == null ? null : mapping.stream().map(FlowMappingVO::toDTO).toList(), label,
				steps == null ? null : steps.stream().map(FlowStepVO::toDTO).toList(), rightFields,
				parameters == null ? null : parameters.stream().map(FlowParameterVO::toDTO).toList(),
				llm == null ? null : llm.toDTO());
	}

	/**
	 * @param row 服务结果
	 * @return 向当前用户展示的内容
	 */
	public static FlowNodeVO fromDTO(FlowNodeDTO row) {
		return new FlowNodeVO(row.id(), row.kind(), row.x(), row.y(), row.inputs(), row.sourceId(), row.tableId(),
				row.tableLabel(), row.fields(), row.field(), row.target(), row.operator(), row.value(), row.other(),
				row.keys(), row.mapping() == null ? null : row.mapping().stream().map(FlowMappingVO::fromDTO).toList(),
				row.label(), row.steps() == null ? null : row.steps().stream().map(FlowStepVO::fromDTO).toList(),
				row.rightFields(),
				row.parameters() == null ? null : row.parameters().stream().map(FlowParameterVO::fromDTO).toList(),
				row.llm() == null ? null : FlowLlmVO.fromDTO(row.llm()));
	}
}
