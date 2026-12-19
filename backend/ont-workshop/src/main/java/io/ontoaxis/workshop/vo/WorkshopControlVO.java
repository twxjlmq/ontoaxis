package io.ontoaxis.workshop.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopControlDTO;
import io.ontoaxis.workshop.enums.WorkshopSelectorPresentation;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "变量输入控件")
public record WorkshopControlVO(
		@NotNull @Size(max = 64) @Schema(description = "绑定的可写变量标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String variable,
		@NotNull @Size(max = 128) @Schema(description = "输入提示",
				requiredMode = Schema.RequiredMode.REQUIRED) String placeholder,
		@NotNull @Size(max = 100) @Schema(description = "字符串下拉选项",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 128) String> options,
		@NotNull @Schema(description = "文本框是否多行", requiredMode = Schema.RequiredMode.REQUIRED) Boolean multiline,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Schema(description = "日期控件是否选择区间，省略为单日期",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boolean range,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "区间结束日期变量",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String endVariable,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Schema(description = "字符串选择器是否多选，省略为单选",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boolean multiple,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "提供选项的字符串数组变量",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String optionsVariable,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "提供选项的对象集合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String optionsSource,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "生成选项的字符串属性",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String optionsProperty,
		@JsonInclude(JsonInclude.Include.NON_NULL) @EnumValue(enumClass = WorkshopSelectorPresentation.class) @Schema(
				description = "字符串选择器样式，省略为下拉框", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				implementation = WorkshopSelectorPresentation.class) String presentation,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "接收筛选条件的对象集合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String filterSource,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "联动筛选的属性",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String filterProperty,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Valid @Schema(description = "日期时间设置，省略时仅选择日期",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) WorkshopDateTimeVO dateTime) {

	/**
	 * @param item 变量输入控件快照
	 * @return 接口展示值
	 */
	public static WorkshopControlVO from(WorkshopControlDTO item) {
		return new WorkshopControlVO(item.variable(), item.placeholder(), item.options(), item.multiline(),
				item.range(), item.endVariable(), item.multiple(), item.optionsVariable(), item.optionsSource(),
				item.optionsProperty(), item.presentation(), item.filterSource(), item.filterProperty(),
				item.dateTime() == null ? null : WorkshopDateTimeVO.from(item.dateTime()));
	}

	/**
	 * @return 校验后的变量输入控件
	 */
	public WorkshopControlDTO toDTO() {
		return new WorkshopControlDTO(variable, placeholder, options, multiline, range, endVariable, multiple,
				optionsVariable, optionsSource, optionsProperty, presentation, filterSource, filterProperty,
				dateTime == null ? null : dateTime.toDTO());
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
