package io.ontoaxis.object.repository.impl;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.service.PublicationTargets;
import org.jooq.DSLContext;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 复用目标行与删除事务互斥。先动作后对象类型，每组按 UUID 统一排序，多个应用发布之间可共享读锁。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqPublicationTargets extends AbstractJooqRepository implements PublicationTargets {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqPublicationTargets.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final String TARGETS = """
			where issuer=? and subject=? and deleted_at is null
			    and id in (select value::uuid from jsonb_array_elements_text(?::jsonb))
			order by id for share
			""";

	/**
	 * @param context 与应用发布事务共用的连接
	 */
	public JooqPublicationTargets(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "PUBLICATION_UNAVAILABLE", "引用目标暂不可用"));
	}

	@Override
	public void reserve(AuthenticatedIdentity actor, Set<String> actions, Set<String> types) {
		reserveTargets(actor, actions, "select id from ont_action_type " + TARGETS, "ACTION");
		reserveTargets(actor, types, "select id from ont_object_type " + TARGETS, "OBJECT_TYPE");
	}

	/**
	 * @param actor 资源所属主体
	 * @param references 待预留的目标集合
	 * @param query 预定义的目标查询
	 * @param kind 稳定日志分类
	 */
	private void reserveTargets(AuthenticatedIdentity actor, Set<String> references, String query, String kind) {
		if (references.isEmpty())
			return;
		Set<UUID> ids = references.stream().map(this::parseUuid).collect(Collectors.toSet());
		int found = requireDslContext().fetch(query, actor.issuer(), actor.subject(), JSON.writeValueAsString(ids))
			.size();
		if (found != ids.size()) {
			LOG.warn("预留应用引用失败 kind={} expected={} found={}", kind, ids.size(), found);
			throw new BusinessException(409, "PUBLICATION_TARGET_CHANGED", "引用目标不可用，请刷新后检查应用绑定");
		}
		LOG.debug("预留应用引用 kind={} count={}", kind, found);
	}

}
