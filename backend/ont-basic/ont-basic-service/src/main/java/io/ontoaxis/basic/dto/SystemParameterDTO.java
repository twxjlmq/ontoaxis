package io.ontoaxis.basic.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 预先声明的整数参数及当前生效值。
 *
 * @param id 参数标识
 * @param code 声明编码
 * @param name 参数名称
 * @param description 生效说明
 * @param minimum 最小值
 * @param maximum 最大值
 * @param defaultValue 默认值
 * @param value 当前生效值
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record SystemParameterDTO(String id, String code, String name, String description, int minimum, int maximum,
		int defaultValue, int value, RecordAuditDTO audit) {
}
