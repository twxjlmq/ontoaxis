package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectChangeDTO;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import io.ontoaxis.object.repository.impl.JooqObjectEventFeed;
import io.ontoaxis.object.service.ObjectEventFeed;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 自动化每次取事件均按当前执行人重新授权，事件与授权规则在同一快照内读取。 展示可使用脱敏属性，条件、绑定和事件值仅允许始终可明文查询的属性。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectEventFeedService implements ObjectEventFeed {

	private final ObjectSecurityService security;

	private final JooqObjectEventFeed feed;

	/**
	 * @param security 当前对象策略
	 * @param feed 类型及提交序列
	 */
	public ObjectEventFeedService(ObjectSecurityService security, JooqObjectEventFeed feed) {
		this.security = security;
		this.feed = feed;
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public boolean restrictedHistory(AuthenticatedIdentity actor, String typeId) {
		var plan = this.security.plan(actor, typeId);
		return this.feed.restrictedHistory(actor, typeId, plan);
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public Map<String, String> propertyTypes(AuthenticatedIdentity actor, String typeId) {
		var plan = this.security.plan(actor, typeId);
		var types = this.feed.propertyTypes(actor, typeId, plan);
		if (!plan.protectedType())
			return types;
		return types.entrySet()
			.stream()
			.filter(entry -> plan.readable().contains(entry.getKey()))
			.collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public Set<String> properties(AuthenticatedIdentity actor, String typeId) {
		return searchable(actor, typeId, this.security.plan(actor, typeId));
	}

	/**
	 * 自动化不能通过字段变化或旧值比较绕过列授权。
	 * @param actor 当前执行人
	 * @param typeId 订阅类型
	 * @param plan 本次读取的授权范围
	 * @return 可参与事件计算的明文属性
	 */
	private Set<String> searchable(AuthenticatedIdentity actor, String typeId, ObjectSecurityPlanDTO plan) {
		var fields = this.feed.propertyTypes(actor, typeId, plan).keySet();
		if (!plan.protectedType())
			return fields;
		return fields.stream().filter(plan.searchable()::contains).collect(Collectors.toUnmodifiableSet());
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public Map<String, String> sampledFields(AuthenticatedIdentity actor, String typeId, String id, long version) {
		var plan = this.security.plan(actor, typeId);
		return this.feed.sampledFields(actor, typeId, id, version, plan, searchable(actor, typeId, plan));
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public long head(AuthenticatedIdentity actor, String typeId) {
		var plan = this.security.plan(actor, typeId);
		return this.feed.head(actor, typeId, plan);
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<ObjectChangeDTO> positions(AuthenticatedIdentity actor, String typeId, String kind, long cursor,
			int limit, boolean latest) {
		return this.feed.positions(actor, typeId, kind, cursor, limit, latest, this.security.plan(actor, typeId));
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ObjectChangeDTO change(AuthenticatedIdentity actor, String typeId, long position) {
		var plan = this.security.plan(actor, typeId);
		return this.feed.change(actor, typeId, position, plan, searchable(actor, typeId, plan));
	}

}
