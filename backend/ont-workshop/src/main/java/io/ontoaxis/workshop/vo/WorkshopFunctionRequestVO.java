package io.ontoaxis.workshop.vo;

import java.util.Map;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.vo.ObjectQueryVO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 函数组件调用必须匹配当前页面版本，不能覆盖组件绑定。
 *
 * @param release 应用发布号，零表示保存的草稿
 * @param version 已打开的应用工作版本
 * @param widgetId 函数组件或图表标识
 * @param objectId 选中对象标识，无对象时传空字符串
 * @param layer 图层序号，普通函数组件省略
 * @param objectSets 以已绑定集合变量标识为键的运行时条件，不含类型或对象属性值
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
				description = "选中的对象实例，没有则为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String objectId,
		@PositiveOrZero @Max(3) @Schema(description = "XY 图层序号，0 为主层，普通函数组件省略",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer layer,
		@Size(max = 24) @Schema(description = "集合变量查询条件，按变量标识提供，分页不影响计算范围",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) Map<@Pattern(
						regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") String, @Valid @NotNull ObjectQueryVO> objectSets) {

	/**
	 * @return 交给函数服务核对的变量与查询，兼容未绑定集合的调用
	 */
	public Map<String, ObjectQueryDTO> queries() {
		return objectSets == null ? Map.of()
				: objectSets.entrySet()
					.stream()
					.collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> entry.getValue().toDTO()));
	}

	/**
	 * 客户端不能覆盖执行主体、函数引用或绑定值。
	 * @param key 未声明的请求字段
	 * @param value 未声明字段的输入
	 */
	@JsonAnySetter
	void reject(String key, Object value) {
		throw new IllegalArgumentException("函数请求包含未声明字段");
	}
}
