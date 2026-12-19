package io.ontoaxis.object.dto;

/**
 * 当前对象定义中一项可见的字段映射，不含实例值。
 *
 * @param field 数据集字段名
 * @param typeCode 对象类型 API 名称
 * @param release 当前类型版本
 * @param property 对象属性 API 名称
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectFieldImpactDTO(String field, String typeCode, long release, String property) {
}
