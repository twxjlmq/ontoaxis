package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 来自本轮真实取样的对象引用。仅交给当前用户，不作为模型输入。
 *
 * @param typeId 对象类型标识
 * @param id 可见实例标识
 * @param title 可见实例标题
 * @param kind 来源类别，OBJECT 或 OBJECT_SET
 * @param name 工具或集合变量名
 * @param total 本次查询匹配的可见对象总数
 * @param targets 允许该引用回写的目标集合变量名
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentObjectCitationDTO(String typeId, String id, String title, String kind, String name, long total,
		List<String> targets) {

	/**
	 * 未声明引用回写的对象。
	 * @param typeId 对象类型标识
	 * @param id 可见实例标识
	 * @param title 可见实例标题
	 * @param kind 来源类别，OBJECT 或 OBJECT_SET
	 * @param name 工具或集合变量名
	 * @param total 本次查询匹配的可见对象总数
	 */
	public AgentObjectCitationDTO(String typeId, String id, String title, String kind, String name, long total) {
		this(typeId, id, title, kind, name, total, List.of());
	}

	@Override
	public String toString() {
		return "AgentObjectCitationDTO[redacted]";
	}
}
