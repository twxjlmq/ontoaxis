package io.ontoaxis.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 向前端提供枚举值、统一显示名称和配置说明，不复制另一份枚举定义。
 *
 * @param <E> 枚举类型
 * @param value 稳定枚举名称，以字符串传输
 * @param label 显示名称
 * @param description 值对应的配置说明
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "枚举候选值及其统一展示说明")
public record EnumOptionVO<E extends Enum<E>>(
		@Schema(description = "稳定枚举值", requiredMode = Schema.RequiredMode.REQUIRED) E value,
		@Schema(description = "显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String label,
		@Schema(description = "配置说明", requiredMode = Schema.RequiredMode.REQUIRED) String description) {
}
