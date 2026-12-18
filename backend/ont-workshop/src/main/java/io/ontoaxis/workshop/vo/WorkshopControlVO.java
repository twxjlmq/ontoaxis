package io.ontoaxis.workshop.vo;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.workshop.dto.WorkshopControlDTO;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "变量输入控件")
public record WorkshopControlVO(
		@NotNull @Size(max = 64) @Schema(description = "绑定的可写标量变量标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String variable,
		@NotNull @Size(max = 128) @Schema(description = "输入提示",
				requiredMode = Schema.RequiredMode.REQUIRED) String placeholder,
		@NotNull @Size(max = 100) @Schema(description = "字符串下拉选项",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 128) String> options,
		@NotNull @Schema(description = "文本框是否多行", requiredMode = Schema.RequiredMode.REQUIRED) Boolean multiline) {

	/**
	 * @param item 变量输入控件快照
	 * @return 接口展示值
	 */
	public static WorkshopControlVO from(WorkshopControlDTO item) {
		return new WorkshopControlVO(item.variable(), item.placeholder(), item.options(), item.multiline());
	}

	/**
	 * @return 校验后的变量输入控件
	 */
	public WorkshopControlDTO toDTO() {
		return new WorkshopControlDTO(variable, placeholder, options, multiline);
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
