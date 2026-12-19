package io.ontoaxis.object.service.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.LinkInstanceDTO;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import io.ontoaxis.object.dto.ObjectFilterDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.OntologyEditDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.ontoaxis.object.security.CurrentObjectAuthorization;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.object.service.ObjectPropertyReader;
import io.ontoaxis.object.service.ObjectSetReader;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

/**
 * 跨模块对象读取入口。仅在显式隔离调用中先重放已验证的动作，再由原查询服务过滤、分页和聚合。 常规请求不创建快照，模型、函数及执行记录不参与对象事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Primary
@Service
public class ScenarioQueryService
		implements ObjectInstanceReader, ObjectPropertyReader, ObjectSetReader, LinkInstanceReader {

	private final ObjectExplorerService objects;

	private final LinkSyncService links;

	private final OntologyScenarioTransactionService transactions;

	private final CurrentObjectAuthorization authorization;

	/**
	 * @param objects 对象和集合原生查询
	 * @param links 关联原生查询
	 * @param transactions 只回滚的短事务
	 * @param authorization 当前主体授权
	 */
	public ScenarioQueryService(ObjectExplorerService objects, LinkSyncService links,
			OntologyScenarioTransactionService transactions, CurrentObjectAuthorization authorization) {
		this.objects = objects;
		this.links = links;
		this.transactions = transactions;
		this.authorization = authorization;
	}

	/** 在调用查询前复核动作执行权限。普通路径直接进入已有只读事务。 */
	private <T> T queryCurrentSnapshot(AuthenticatedIdentity actor, Supplier<T> original,
			Function<OntologyScenario, T> isolated) {
		OntologySnapshot scope = OntologySnapshot.current(actor);
		if (scope == null)
			return original.get();
		List<OntologyEditDTO> edits = scope.forQuery();
		if (edits.isEmpty())
			this.authorization.requireInstanceRead(actor);
		else
			this.authorization.requireActionExecution(actor);
		return this.transactions.query(actor, edits, isolated);
	}

	@Override
	public AccessPage<ObjectInstanceDTO> query(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query) {
		return queryCurrentSnapshot(actor, () -> this.objects.query(actor, typeId, query), scenario -> {
			AccessPage<ObjectInstanceDTO> rows = this.objects.query(actor, typeId, scenario.resolveQuery(query));
			return new AccessPage<>(rows.items().stream().map(scenario::preview).toList(), rows.total());
		});
	}

	@Override
	public Map<String, String> visibleProperties(AuthenticatedIdentity actor, String typeId, String id) {
		return queryCurrentSnapshot(actor, () -> this.objects.visibleProperties(actor, typeId, id),
				scenario -> this.objects.visibleProperties(actor, typeId, scenario.objectId(id)));
	}

	@Override
	public Map<String, Long> members(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query, int limit) {
		return queryCurrentSnapshot(actor, () -> this.objects.members(actor, typeId, query, limit), scenario -> {
			Map<String, Long> results = new LinkedHashMap<>();
			this.objects.members(actor, typeId, scenario.resolveQuery(query), limit)
				.forEach((id, version) -> results.put(scenario.alias(id), version));
			return results;
		});
	}

	@Override
	public void validateFilters(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters) {
		this.objects.validateFilters(actor, typeId, filters);
	}

	@Override
	public long count(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters) {
		return countQuery(actor, typeId, new ObjectQueryDTO("", filters, "", false, 1, 1));
	}

	@Override
	public long countQuery(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query) {
		return queryCurrentSnapshot(actor, () -> this.objects.countQuery(actor, typeId, query),
				scenario -> this.objects.countQuery(actor, typeId, scenario.resolveQuery(query)));
	}

	@Override
	public void validateAggregation(AuthenticatedIdentity actor, String typeId, List<String> dimensions,
			ObjectAggregateOperator operator, String measure) {
		this.objects.validateAggregation(actor, typeId, dimensions, operator, measure);
	}

	@Override
	public List<ObjectBucketDTO> aggregate(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query,
			List<String> dimensions, ObjectAggregateOperator operator, String measure) {
		return queryCurrentSnapshot(actor,
				() -> this.objects.aggregate(actor, typeId, query, dimensions, operator, measure),
				scenario -> this.objects.aggregate(actor, typeId, scenario.resolveQuery(query), dimensions, operator,
						measure));
	}

	@Override
	public AccessPage<LinkInstanceDTO> instances(AuthenticatedIdentity actor, String typeId, String objectId,
			boolean outgoingOnly, boolean history, int page, int size) {
		return queryCurrentSnapshot(actor,
				() -> this.links.instances(actor, typeId, objectId, outgoingOnly, history, page, size), scenario -> {
					AccessPage<LinkInstanceDTO> rows = this.links.instances(actor, typeId, scenario.objectId(objectId),
							outgoingOnly, history, page, size);
					return new AccessPage<>(rows.items().stream().map(scenario::preview).toList(), rows.total());
				});
	}

}
