package io.ontoaxis.core.repository.jpa;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import io.ontoaxis.core.SupportRecordCreator;
import io.ontoaxis.core.dto.UserDataScopeDTO;

import org.springframework.data.jpa.domain.Specification;

/**
 * 为 JPA 查询提供与单条权限判定一致的创建人和业务负责人条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class DataScopeSpecification {

	private DataScopeSpecification() {
	}

	/**
	 * 仅用于由一个可信身份域独占、且创建人由服务端填充的表。
	 * @param <T> 具有创建人 ID 映射的实体
	 * @param scope 入口提供的操作范围
	 * @param dataIssuer 数据所属身份域，来自服务端配置
	 * @return 限制创建人的查询条件
	 */
	public static <T extends SupportRecordCreator> Specification<T> forCreator(UserDataScopeDTO scope,
			String dataIssuer) {
		return (root, query, builder) -> scope != null && scope.issuer().equals(dataIssuer)
				? createOwnerPredicate(scope, builder, root.get("creatorId")) : builder.disjunction();
	}

	/**
	 * 用于记录中同时有身份源与主体字段的资源。
	 * @param scope 可信范围
	 * @param builder 当前查询构造器
	 * @param issuer 记录所属身份域
	 * @param owner 数据库中的创建人或业务负责人
	 * @return 归属条件，未提供范围时拒绝
	 */
	public static Predicate createDataScopePredicate(UserDataScopeDTO scope, CriteriaBuilder builder,
			Expression<String> issuer, Expression<String> owner) {
		return scope == null ? builder.disjunction()
				: builder.and(builder.equal(issuer, scope.issuer()), createOwnerPredicate(scope, builder, owner));
	}

	/**
	 * @param scope 可信范围
	 * @param builder 当前查询构造器
	 * @param owner 可信归属主体
	 * @return 空集合不匹配任何记录，全量仍要求归属有效
	 */
	private static Predicate createOwnerPredicate(UserDataScopeDTO scope, CriteriaBuilder builder,
			Expression<String> owner) {
		if (scope.all()) {
			return builder.notEqual(builder.trim(owner), "");
		}
		return scope.userIds().isEmpty() ? builder.disjunction() : owner.in(scope.userIds());
	}

}
