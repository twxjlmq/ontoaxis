package io.ontoaxis.logic.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.logic.dto.LogicArgumentDTO;
import io.ontoaxis.logic.enums.LogicArgumentKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 块参数。
 *
 * @param kind 引用或常量类型
 * @param value 引用名称或常量文本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "块参数")
public record LogicArgumentVO(
		@NotNull @EnumValue(enumClass = LogicArgumentKind.class) @Schema(description = "引用或常量类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = LogicArgumentKind.class) String kind,
		@NotNull @Size(max = 8192) @Schema(description = "引用名称或常量文本",
				requiredMode = Schema.RequiredMode.REQUIRED) String value) {

	/**
	 * @param source 函数服务返回的数据
	 * @return 块参数视图
	 */
	public static LogicArgumentVO from(LogicArgumentDTO source) {
		return new LogicArgumentVO(source.kind(), source.value());
	}

	/**
	 * @return 函数服务使用的块参数
	 */
	public LogicArgumentDTO toDTO() {
		return new LogicArgumentDTO(this.kind, this.value);
	}

	/**
	 * 拒绝未声明字段，避免调用方误传身份或执行选项。
	 * @param key 字段名
	 * @param value 字段值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("函数请求包含未声明的字段");
	}

}
