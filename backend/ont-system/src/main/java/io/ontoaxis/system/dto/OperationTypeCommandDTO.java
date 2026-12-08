package io.ontoaxis.system.dto;

/**
 * 提供操作类型新增或完整更新命令，版本仅更新时必需。
 *
 * @param code 稳定语义编码，更新不能改变
 * @param name 最多80字名称
 * @param description 最多500字，可为空字符串
 * @param enabled 是否允许新增引用
 * @param sortOrder 零至十万排序值
 * @param version 更新预期版本，创建可空
 * @author 乌草坡
 * @since 0.1.0
 */
public record OperationTypeCommandDTO(String code, String name, String description, Boolean enabled, Integer sortOrder,
		Integer version) {
}
