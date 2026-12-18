package io.ontoaxis.workshop.dto;

import java.util.List;

/**
 * 变量输入控件。
 *
 * @param variable 绑定的可写标量变量标识
 * @param placeholder 输入提示
 * @param options 字符串下拉选项
 * @param multiline 文本框是否多行
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopControlDTO(String variable, String placeholder, List<String> options, boolean multiline) {

	/** 固定已校验的配置，避免调用者修改发布内容。 */
	public WorkshopControlDTO {
		options = List.copyOf(options);
	}

}
