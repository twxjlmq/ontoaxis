package io.ontoaxis.workshop.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 应用页面。
 *
 * @param id 页面标识
 * @param name 页面名称
 * @param sections 按顺序排列的分区
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "应用页面")
public record WorkshopPageVO(
		@NotNull @Pattern(regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") @Schema(description = "页面标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@NotBlank @Size(max = 100) @Schema(description = "页面名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 20) @Schema(description = "按顺序排列的分区",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid WorkshopSectionVO> sections) {

	/**
	 * @param item 应用页面快照
	 * @return 接口展示值
	 */
	public static WorkshopPageVO from(WorkshopPageDTO item) {
		return new WorkshopPageVO(item.id(), item.name(),
				item.sections().stream().map(WorkshopSectionVO::from).toList());
	}

	/**
	 * @return 校验后交给应用服务的应用页面
	 */
	public WorkshopPageDTO toDTO() {
		return new WorkshopPageDTO(id, name, sections.stream().map(WorkshopSectionVO::toDTO).toList());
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
