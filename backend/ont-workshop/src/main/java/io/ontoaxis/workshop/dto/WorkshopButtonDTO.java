package io.ontoaxis.workshop.dto;

import java.util.List;

/**
 * 按钮组内的独立按钮。
 *
 * @param label 按钮文字
 * @param style 按钮外观
 * @param disabledWhen 禁用条件的布尔变量标识，无条件为空
 * @param events 点击时顺序执行的事件
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopButtonDTO(String label, String style, String disabledWhen, List<WorkshopEventDTO> events) {

	/** 固定已校验的配置，避免调用者修改发布内容。 */
	public WorkshopButtonDTO {
		events = List.copyOf(events);
	}

}
