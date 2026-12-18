package io.ontoaxis.basic.vo;

import io.ontoaxis.basic.dto.SystemParameterDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 系统参数的声明和生效值。
 *
 * @param id 参数标识
 * @param code 预声明编码
 * @param name 参数名称
 * @param description 生效条件及影响
 * @param minimum 最小值
 * @param maximum 最大值
 * @param defaultValue 默认值
 * @param value 当前生效的整数
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "系统参数的声明和生效值")
public record SystemParameterVO(@Schema(description = "参数标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "预声明编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "参数名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "生效条件及影响", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "最小值", requiredMode = Schema.RequiredMode.REQUIRED) int minimum,
		@Schema(description = "最大值", requiredMode = Schema.RequiredMode.REQUIRED) int maximum,
		@Schema(description = "默认值", requiredMode = Schema.RequiredMode.REQUIRED) int defaultValue,
		@Schema(description = "当前生效的整数", requiredMode = Schema.RequiredMode.REQUIRED) int value,
		@Schema(description = "创建和修改记录", nullable = true) RecordAuditDTO audit) {
	/**
	 * @param source 业务快照
	 * @return 管理页面所需的字段
	 */
	public static SystemParameterVO fromDTO(SystemParameterDTO source) {
		return new SystemParameterVO(source.id(), source.code(), source.name(), source.description(), source.minimum(),
				source.maximum(), source.defaultValue(), source.value(), source.audit());
	}
}
