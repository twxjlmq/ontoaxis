package io.ontoaxis.object.repository.impl;

import io.ontoaxis.object.security.ObjectApplicationScope;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

/**
 * 关联与图查询共用的端点范围。策略先于路径数限制生效。 受保护的端点只展示实例标识，避免经由旧标题、业务主键或关联冗余属性读取原值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ObjectEndpointScope {

	private ObjectEndpointScope() {
	}

	/**
	 * @param db 当前快照
	 * @param plans 主体有权查看的受保护类型
	 * @param args 端点谓词的绑定值，置于原查询参数之前
	 * @return 供后续端点关联复用的公共表达式
	 */
	static String endpoints(DSLContext db, Map<String, ObjectSecurityPlanDTO> plans, List<Object> args) {
		org.jooq.Condition allowed = ObjectApplicationScope.current() == null ? DSL.condition("guard.type_id is null")
				: DSL.falseCondition();
		for (var entry : plans.entrySet()) {
			var plan = entry.getValue();
			if (plan.protectedType())
				allowed = allowed
					.or(DSL.condition("guard.type_id={0}", DSL.val(UUID.fromString(entry.getKey()))).and(plan.rows()));
		}
		args.addAll(db.extractBindValues(allowed));
		return """
				endpoints as not materialized (
				    select endpoint.id,endpoint.type_id,endpoint.deleted_at, guard.type_id is not null as protected_type,
				        case when guard.type_id is null then endpoint.properties else '{}'::jsonb end as properties,
				        case when guard.type_id is null then endpoint.business_key else endpoint.id::text end as business_key
				    from ont_object_instance endpoint
				    left join ont_object_security guard on guard.type_id=endpoint.type_id and guard.enabled
				    where
				"""
				+ db.render(allowed) + ") ";
	}

}
