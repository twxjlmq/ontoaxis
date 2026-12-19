package io.ontoaxis.object.service;

import java.util.List;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import io.ontoaxis.object.dto.ObjectFilterDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;

/**
 * 在对象浏览器的可见范围内校验并统计集合，不向调用模块暴露实例内容。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ObjectSetReader {

	/**
	 * @param actor 当前执行人
	 * @param typeId 绑定类型
	 * @param query 查询条件
	 * @param limit 本次最大允许的成员数量，超限拒绝整次采样
	 * @return 满足条件的成员标识与对象版本，不含属性
	 */
	java.util.Map<String, Long> members(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query, int limit);

	/**
	 * 仅校验类型和筛选条件，不扫描实例。
	 * @param actor 执行身份
	 * @param typeId 对象类型标识
	 * @param filters 同时满足的筛选条件，空列表表示全部
	 */
	void validateFilters(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters);

	/**
	 * 按取样时的可见范围重新校验条件并统计集合。
	 * @param actor 执行身份
	 * @param typeId 对象类型标识
	 * @param filters 同时满足的筛选条件，空列表表示全部
	 * @return 满足条件且未删除的实例数
	 */
	long count(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters);

	/**
	 * @param actor 当前执行人
	 * @param typeId 已绑定的对象类型
	 * @param query 含集合运算、搜索和过滤的查询
	 * @return 分页之前的对象总数
	 */
	long countQuery(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query);

	/**
	 * 在发布定义时验证可见属性及度量类型，不查询实例。
	 * @param actor 当前执行人
	 * @param typeId 已绑定的对象类型
	 * @param dimensions 分组及可选分段属性
	 * @param operator 聚合算子
	 * @param measure 数值属性，计数时传空串
	 */
	void validateAggregation(AuthenticatedIdentity actor, String typeId, List<String> dimensions,
			ObjectAggregateOperator operator, String measure);

	/**
	 * @param actor 当前执行人
	 * @param typeId 已绑定的对象类型
	 * @param query 集合查询条件
	 * @param dimensions 分组及可选分段属性
	 * @param operator 聚合算子
	 * @param measure 数值属性，计数时传空串
	 * @return 整个可见集合的分组结果
	 */
	List<ObjectBucketDTO> aggregate(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query,
			List<String> dimensions, ObjectAggregateOperator operator, String measure);

}
