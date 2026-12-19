package io.ontoaxis.workshop.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 变量输入控件。
 *
 * @param variable 绑定的可写变量标识
 * @param placeholder 输入提示
 * @param options 字符串下拉选项
 * @param multiline 文本框是否多行
 * @param range 日期控件是否选择区间，省略为单日期
 * @param endVariable 区间结束日期变量
 * @param multiple 字符串选择器是否多选，省略为单选
 * @param optionsVariable 提供选项的字符串数组变量
 * @param optionsSource 提供选项的对象集合
 * @param optionsProperty 生成选项的字符串属性
 * @param presentation 字符串选择器样式，省略为下拉框
 * @param filterSource 接收筛选条件的对象集合
 * @param filterProperty 联动筛选的属性
 * @param dateTime 日期时间设置，省略时仅选择日期
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopControlDTO(String variable, String placeholder, List<String> options, boolean multiline,
		@JsonInclude(JsonInclude.Include.NON_NULL) Boolean range,
		@JsonInclude(JsonInclude.Include.NON_NULL) String endVariable,
		@JsonInclude(JsonInclude.Include.NON_NULL) Boolean multiple,
		@JsonInclude(JsonInclude.Include.NON_NULL) String optionsVariable,
		@JsonInclude(JsonInclude.Include.NON_NULL) String optionsSource,
		@JsonInclude(JsonInclude.Include.NON_NULL) String optionsProperty,
		@JsonInclude(JsonInclude.Include.NON_NULL) String presentation,
		@JsonInclude(JsonInclude.Include.NON_NULL) String filterSource,
		@JsonInclude(JsonInclude.Include.NON_NULL) String filterProperty,
		@JsonInclude(JsonInclude.Include.NON_NULL) WorkshopDateTimeDTO dateTime) {

	/** 固定已校验的配置，避免调用者修改发布内容。 */
	public WorkshopControlDTO {
		options = List.copyOf(options);
	}

	/**
	 * 沿用未配置扩展选项的组件定义。
	 * @param variable 绑定的可写变量标识
	 * @param placeholder 输入提示
	 * @param options 字符串下拉选项
	 * @param multiline 文本框是否多行
	 */
	public WorkshopControlDTO(String variable, String placeholder, List<String> options, boolean multiline) {
		this(variable, placeholder, options, multiline, null, null, null, null, null, null, null, null, null, null);
	}

}
