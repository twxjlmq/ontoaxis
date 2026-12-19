package io.ontoaxis.workshop.vo;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.workshop.dto.WorkshopLayerFunctionDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * XY 图层固定的聚合函数引用。
 *
 * @param refId 函数标识，草稿未选时为空串
 * @param version 函数发布版本，草稿未选时为零
 * @param bindings 输入参数名称与值来源
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "XY 图层固定的聚合函数引用")
public record WorkshopLayerFunctionVO(
		@NotNull @Pattern(regexp = "(?:[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12})?") @Schema(
				description = "函数标识，草稿未选时为空串", requiredMode = Schema.RequiredMode.REQUIRED) String refId,
		@NotNull @PositiveOrZero @Schema(description = "函数发布版本，草稿未选时为零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Size(max = 24) @Schema(description = "输入参数名称与值来源",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 64) String, @NotNull @Size(
						max = 8192) String> bindings) {

	/**
	 * @param item 快照中的可选函数引用
	 * @return 可选的接口展示值
	 */
	public static WorkshopLayerFunctionVO from(WorkshopLayerFunctionDTO item) {
		return item == null ? null : new WorkshopLayerFunctionVO(item.refId(), item.version(), item.bindings());
	}

	/**
	 * @return 已验证的函数引用
	 */
	public WorkshopLayerFunctionDTO toDTO() {
		return new WorkshopLayerFunctionDTO(refId, version, bindings);
	}

	/**
	 * @param key 未知字段
	 * @param value 传入值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("应用配置包含未声明的字段");
	}

}
