package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionTypeDTO;
import io.ontoaxis.object.repository.impl.JooqActionTypeRepository;
import io.ontoaxis.object.service.ActionTypeReader;
import io.ontoaxis.object.service.PublishedAppReferences;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 按当前元模型核验规则后发布动作类型。动作执行另行获取可信定义。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ActionTypeService implements ActionTypeReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(ActionTypeService.class);

	private final JooqActionTypeRepository actionTypes;

	private final ActionMutationService mutationService;

	private final PublishedAppReferences publishedAppReferences;

	private final ObjectSecurityService security;

	/**
	 * @param actionTypes 类型和历史版本
	 * @param mutationService 效果和提交条件校验器
	 * @param publishedAppReferences 生效应用的引用查询
	 * @param security 当前执行人对象授权
	 */
	public ActionTypeService(JooqActionTypeRepository actionTypes, ActionMutationService mutationService,
			PublishedAppReferences publishedAppReferences, ObjectSecurityService security) {
		this.security = security;
		this.publishedAppReferences = publishedAppReferences;
		this.actionTypes = actionTypes;
		this.mutationService = mutationService;
	}

	/**
	 * @param actor 负责人
	 * @param query 名称搜索词
	 * @param typeId 对象类型或空串
	 * @param page 页码
	 * @param size 每页条数
	 * @return 动作目录
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<ActionTypeDTO> list(AuthenticatedIdentity actor, String query, String typeId, int page,
			int size) {
		PageRequest.validateSearch(query, page, size);
		return actionTypes.list(actor, query.strip(), typeId, page, size);
	}

	/**
	 * @param actor 负责人
	 * @param id 动作标识
	 * @param release 历史版本，零表示当前
	 * @return 动作类型
	 */
	@Override
	public ActionTypeDTO detail(AuthenticatedIdentity actor, String id, long release) {
		return release == 0 ? actionTypes.loadActionType(actor, id, false) : actionTypes.historical(actor, id, release);
	}

	/**
	 * 原子创建或更新动作定义并发布版本。
	 * @param actor 负责人
	 * @param id 更新时指定动作标识
	 * @param version 当前版本，新建为零
	 * @param definition 要发布的完整定义
	 * @return 已发布的版本
	 */
	@Transactional
	public ActionTypeDTO save(AuthenticatedIdentity actor, String id, long version, ActionDefinitionDTO definition) {
		if ((id == null) != (version == 0))
			throw new BusinessException(422, "ACTION_VERSION", "新建版本须为零，修改须指定当前版本");
		if (!definition.reviewer().equals(definition.reviewer().strip())
				|| actor.subject().equals(definition.reviewer()))
			throw new BusinessException(422, "ACTION_REVIEWER", "请选择其他用户作为审批人");
		String key = id == null ? UUID.randomUUID().toString() : id;
		if (id != null && actionTypes.loadActionType(actor, id, true).version() != version)
			throw new BusinessException(409, "ACTION_CONFLICT", "动作版本已变更，请刷新重试");
		mutationService.validatePublication(actor, definition);
		actionTypes.write(actor, key, version, definition);
		LOG.info("发布动作类型 actionId={} version={} effect={} review={}", key, version + 1, definition.effect(),
				!definition.reviewer().isEmpty());
		return actionTypes.loadActionType(actor, key, false);
	}

	/**
	 * @param actor 负责人
	 * @param id 动作标识
	 * @param version 预期版本
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		actionTypes.loadActionType(actor, id, true);
		if (this.publishedAppReferences.usesAction(actor, id)) {
			LOG.warn("删除动作类型被已发布应用引用阻止 actionId={} version={}", id, version);
			throw new BusinessException(409, "ACTION_IN_USE", "动作仍被已发布应用引用，请先调整应用");
		}
		actionTypes.delete(actor, id, version);
		LOG.info("删除动作类型 actionId={} version={}", id, version);
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<ActionTypeDTO> available(AuthenticatedIdentity actor, String query, String typeId, int page,
			int size) {
		PageRequest.validateSearch(query, page, size);
		return this.actionTypes.available(actor, security.authorized(actor), query.strip(), typeId, page, size);
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ActionTypeDTO availableDetail(AuthenticatedIdentity actor, String id, long release) {
		return this.actionTypes.availableDetail(actor, security.authorized(actor), id, release);
	}

}
