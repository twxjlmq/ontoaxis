package io.ontoaxis.core.repository.jooq;

import io.ontoaxis.core.dto.UserDataScopeDTO;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.impl.DSL;

/**
 * 将用户范围编译为可供查询、统计及写入共用的 jOOQ 绑定条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class DataScopeConditionFactory {

	private DataScopeConditionFactory() {
	}

	/**
	 * @param scope 服务端已解析的操作范围
	 * @param issuerField 归属签发者字段。仅限已保证单一身份源的表可传入可信配置的绑定值
	 * @param creatorIdField 真实创建人或业务负责人标识字段
	 * @return 分页或执行写入前与业务条件合并的行过滤条件
	 */
	public static Condition createDataScopeCondition(UserDataScopeDTO scope, Field<String> issuerField,
			Field<String> creatorIdField) {
		if (scope == null || (!scope.all() && scope.userIds().isEmpty())) {
			return DSL.falseCondition();
		}
		Condition visible = scope.all() ? DSL.trim(creatorIdField).ne("") : creatorIdField.in(scope.userIds());
		return issuerField.eq(scope.issuer()).and(visible);
	}

}
