package io.ontoaxis.access.service.impl;

import io.ontoaxis.core.dto.ResolvedDataScopeDTO;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.impl.DSL;

import org.springframework.stereotype.Component;

/**
 * 将已解析的数据范围编译成绑定值的jOOQ条件，必须在分页、统计和写入之前合并。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class DataScopeConditionFactory {

	/**
	 * 创建同一签发者内的所有者或部门范围，不拼接SQL文本。
	 * @param scope 服务端已解析范围
	 * @param issuerField 资源归属签发者字段
	 * @param ownerSubjectField 资源所有者主体字段
	 * @param departmentField 资源归属部门字段
	 * @return 可组合到查询、统计、更新和删除WHERE的条件
	 */
	public Condition createCondition(ResolvedDataScopeDTO scope, Field<String> issuerField,
			Field<String> ownerSubjectField, Field<String> departmentField) {
		if (scope == null || scope.issuer() == null || scope.issuer().isBlank())
			return DSL.falseCondition();
		Condition knownOwner = ownerSubjectField.isNotNull().and(DSL.trim(ownerSubjectField).ne(""));
		Condition knownDepartment = departmentField.isNotNull().and(DSL.trim(departmentField).ne(""));
		Condition visible = scope.all() ? knownOwner.or(knownDepartment) : DSL.falseCondition();
		if (!scope.all() && !scope.userIds().isEmpty())
			visible = visible.or(ownerSubjectField.in(scope.userIds()));
		if (!scope.all() && !scope.departmentIds().isEmpty())
			visible = visible.or(departmentField.in(scope.departmentIds()));
		return issuerField.eq(scope.issuer()).and(visible);
	}

}
