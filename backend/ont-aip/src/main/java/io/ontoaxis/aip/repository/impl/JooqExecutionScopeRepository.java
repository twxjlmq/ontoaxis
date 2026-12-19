package io.ontoaxis.aip.repository.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import org.jooq.ResultQuery;

import org.springframework.stereotype.Repository;

/**
 * 只从当前主体的实际记录提取候选标识。最终可见范围由各资源模块按当前授权核定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqExecutionScopeRepository extends AbstractJooqRepository {

	// 模型归属于直接调用者，跨越查询时间起点时仍要核验对应资源。
	private static final String CANDIDATES = """
			select distinct case when s.kind='MODEL' then m.kind else s.kind end as kind,s.resource_id
			from ont_aip_execution_span s
			left join ont_aip_execution_span m on s.kind='MODEL' and s.parent_id=m.id and s.trace_id=m.trace_id
			  and m.issuer=s.issuer and m.creator_id=s.creator_id and m.kind in ('AGENT','AI_LOGIC')
			where s.issuer=? and s.creator_id=? and (s.kind<>'MODEL' or m.id is not null)
			  and s.resource_id ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
			""";

	/**
	 * @param context 可选业务数据源
	 */
	public JooqExecutionScopeRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "TRACE_UNAVAILABLE", "调用链存储不可用"));
	}

	/**
	 * @param actor 查询主体
	 * @param days 已校验的查询天数
	 * @return 当前窗口出现的资源
	 */
	public Map<String, List<String>> recent(AuthenticatedIdentity actor, int days) {
		return group(requireDslContext().resultQuery(CANDIDATES + " and s.create_time>=now()-?*interval '1 day'",
				actor.issuer(), actor.subject(), days));
	}

	/**
	 * @param actor 查询主体
	 * @param traceId 指定链路
	 * @return 指定链路涉及的资源
	 */
	public Map<String, List<String>> trace(AuthenticatedIdentity actor, String traceId) {
		return group(requireDslContext().resultQuery(CANDIDATES + " and s.trace_id=?", actor.issuer(), actor.subject(),
				UUID.fromString(traceId)));
	}

	/**
	 * @param actor 查询主体
	 * @param kind 调用类型
	 * @param resourceId 资源标识
	 * @param requestId 原运行请求标识
	 * @return 此次请求所属链路涉及的资源
	 */
	public Map<String, List<String>> lookup(AuthenticatedIdentity actor, String kind, String resourceId,
			String requestId) {
		return group(requireDslContext().resultQuery(CANDIDATES + """
				and s.trace_id in (select trace_id from ont_aip_execution_span where issuer=? and creator_id=?
				    and kind=? and resource_id=? and request_id=?)
				""", actor.issuer(), actor.subject(), actor.issuer(), actor.subject(), kind, resourceId, requestId));
	}

	/** 同一资源多次执行只需一次可见性核对。 */
	private Map<String, List<String>> group(ResultQuery<?> query) {
		return query.fetch()
			.stream()
			.collect(Collectors.groupingBy(row -> row.get("kind", String.class),
					Collectors.mapping(row -> row.get("resource_id", String.class), Collectors.toList())));
	}

}
