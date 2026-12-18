package io.ontoaxis.workshop.dto;

import java.util.List;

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
public record WorkshopDefinitionDTO(String name, String description, List<WorkshopVariableDTO> variables,
		List<WorkshopPageDTO> pages) {

	/**
	 * 固定集合，防止校验后的配置被修改。
	 */
	public WorkshopDefinitionDTO {
		variables = List.copyOf(variables);
		pages = List.copyOf(pages);
	}

}
