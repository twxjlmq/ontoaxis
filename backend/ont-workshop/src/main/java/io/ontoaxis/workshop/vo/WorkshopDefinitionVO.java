package io.ontoaxis.workshop.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 应用定义。
 *
 * @param name 应用名称
 * @param description 应用说明
 * @param variables 应用变量
 * @param pages 应用页面，至少一页
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "应用定义")
public record WorkshopDefinitionVO(
		@NotBlank @Size(max = 100) @Schema(description = "应用名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 1000) @Schema(description = "应用说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@NotNull @Size(max = 50) @Schema(description = "应用变量",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid WorkshopVariableVO> variables,
		@NotNull @Size(min = 1, max = 20) @Schema(description = "应用页面，至少一页",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid WorkshopPageVO> pages) {

	/**
	 * @param item 应用定义快照
	 * @return 接口展示值
	 */
	public static WorkshopDefinitionVO from(WorkshopDefinitionDTO item) {
		return new WorkshopDefinitionVO(item.name(), item.description(),
				item.variables().stream().map(WorkshopVariableVO::from).toList(),
				item.pages().stream().map(WorkshopPageVO::from).toList());
	}

	/**
	 * @return 校验后交给应用服务的应用定义
	 */
	public WorkshopDefinitionDTO toDTO() {
		return new WorkshopDefinitionDTO(name, description, variables.stream().map(WorkshopVariableVO::toDTO).toList(),
				pages.stream().map(WorkshopPageVO::toDTO).toList());
	}

	/**
	 * 拒绝未声明的额外配置。
	 * @param key 未知字段
	 * @param value 传入值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("应用配置包含未声明的字段");
	}

}
