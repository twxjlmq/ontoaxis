package io.ontoaxis.workshop.dto;

import java.util.List;

/**
 * 应用页面。
 *
 * @param id 页面标识
 * @param name 页面名称
 * @param sections 按顺序排列的分区
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopPageDTO(String id, String name, List<WorkshopSectionDTO> sections) {

	/**
	 * 固定集合，防止校验后的配置被修改。
	 */
	public WorkshopPageDTO {
		sections = List.copyOf(sections);
	}

}
