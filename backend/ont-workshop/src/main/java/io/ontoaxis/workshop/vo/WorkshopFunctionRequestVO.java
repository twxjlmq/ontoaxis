package io.ontoaxis.workshop.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Positive;

/**
 * 函数组件调用必须匹配当前页面版本，不能覆盖组件绑定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "运行应用中配置的函数")
public record WorkshopFunctionRequestVO(
		@NotNull @PositiveOrZero @Schema(description = "当前发布号，零表示已保存草稿",
				requiredMode = Schema.RequiredMode.REQUIRED) Long release,
		@NotNull @Positive @Schema(description = "已打开的应用工作版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Pattern(regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") @Schema(description = "函数组件标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String widgetId,
		@NotNull @Pattern(regexp = "(?:[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12})?") @Schema(
				description = "选中的对象实例，没有则为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String objectId) {
	/** 客户端不能覆盖执行主体、函数引用或绑定值。 */
	@JsonAnySetter
	void reject(String key, Object value) {
		throw new IllegalArgumentException("函数请求包含未声明字段");
	}
}
