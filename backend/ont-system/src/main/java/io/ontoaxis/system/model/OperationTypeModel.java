package io.ontoaxis.system.model;

import io.ontoaxis.core.Auditable;

/**
 * 映射 ont_operation_type 的操作语义定义与编辑版本。
 *
 * @param id 稳定类型标识
 * @param code 不可变语义编码
 * @param name 展示名称
 * @param description 非空说明，可为空字符串
 * @param builtin 内置类型不可删除
 * @param enabled 是否允许新增引用
 * @param sortOrder 排序值
 * @param version 编辑版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record OperationTypeModel(String id, String code, String name, String description, boolean builtin,
		boolean enabled, int sortOrder, int version) implements Auditable {
}
