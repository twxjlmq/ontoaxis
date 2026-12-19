package io.ontoaxis.object.service.impl;

import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.dto.ObjectSetSummaryDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.repository.impl.JooqSavedObjectSetRepository;
import io.ontoaxis.object.service.SavedObjectSetReader;
import io.ontoaxis.object.service.SavedSetReferences;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 保存和解析个人对象集合。动态条件始终按当前类型复核，固定清单仅返回仍可访问的成员。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SavedObjectSetService implements SavedObjectSetReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(SavedObjectSetService.class);

	private final JooqSavedObjectSetRepository jooqSavedObjectSetRepository;

	private final ObjectExplorerService objectExplorerService;

	private final JooqObjectTypeRepository jooqObjectTypeRepository;

	private final List<SavedSetReferences> references;

	@Override
	@Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
	public void reserve(AuthenticatedIdentity actor, String id) {
		this.jooqSavedObjectSetRepository.reserve(actor, id);
	}

	/**
	 * @param jooqSavedObjectSetRepository 个人集合及版本
	 * @param objectExplorerService 现行查询规则
	 * @param jooqObjectTypeRepository 类型写入锁
	 * @param references 已发布集合依赖
	 */
	public SavedObjectSetService(JooqSavedObjectSetRepository jooqSavedObjectSetRepository,
			ObjectExplorerService objectExplorerService, JooqObjectTypeRepository jooqObjectTypeRepository,
			List<SavedSetReferences> references) {
		this.references = List.copyOf(references);
		this.jooqSavedObjectSetRepository = jooqSavedObjectSetRepository;
		this.objectExplorerService = objectExplorerService;
		this.jooqObjectTypeRepository = jooqObjectTypeRepository;
	}

	/**
	 * @param actor 本人身份
	 * @param typeId 必选类型
	 * @param q 检索词
	 * @param page 页码
	 * @param size 分页大小
	 * @return 此类型下保存的个人集合
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<ObjectSetSummaryDTO> list(AuthenticatedIdentity actor, String typeId, String q, int page,
			int size) {
		PageRequest.validateSearch(q, page, size);
		this.objectExplorerService.visibleType(actor, typeId);
		LOG.trace("查询个人集合 typeId={} page={} size={}", typeId, page, size);
		return this.jooqSavedObjectSetRepository.list(actor, typeId, q.strip(), page, size);
	}

	/**
	 * @param actor 本人身份
	 * @param id 集合标识
	 * @param page 页码
	 * @param size 分页大小
	 * @return 含当前版本的历史摘要
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<ObjectSetSummaryDTO> history(AuthenticatedIdentity actor, String id, int page, int size) {
		PageRequest.validateSearch("", page, size);
		var row = this.jooqSavedObjectSetRepository.detail(actor, id, 0);
		this.objectExplorerService.visibleType(actor, row.summary().typeId());
		return this.jooqSavedObjectSetRepository.history(actor, id, page, size);
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public SavedObjectSetDTO detail(AuthenticatedIdentity actor, String id, long version) {
		if (version < 0)
			throw invalid();
		var stored = this.jooqSavedObjectSetRepository.detail(actor, id, version);
		var meta = stored.summary();
		LOG.debug("读取对象集合 setId={} version={} kind={}", id, meta.version(), meta.kind());
		if ("STATIC".equals(meta.kind())) {
			var members = this.objectExplorerService.visibleMembers(actor, meta.typeId(), stored.ids());
			var step = new ObjectSetStepDTO(ObjectSetOperator.MATCH, "", List.of(), members);
			return new SavedObjectSetDTO(meta, new ObjectQueryDTO("", List.of(), "", true, 1, 20, List.of(step), ""),
					members);
		}
		return new SavedObjectSetDTO(meta, this.objectExplorerService.savedQuery(actor, meta.typeId(), stored.query()),
				List.of());
	}

	/**
	 * @param actor 本人身份
	 * @param input 当前集合和预期版本
	 * @return 已保存的可用集合
	 */
	@Transactional
	public SavedObjectSetDTO save(AuthenticatedIdentity actor, SavedObjectSetDTO input) {
		var meta = input.summary();
		if (meta.id().isEmpty() != (meta.version() == 0) || meta.version() < 0 || meta.name().isBlank()
				|| meta.name().indexOf(0) >= 0 || meta.description().indexOf(0) >= 0)
			throw invalid();
		this.jooqObjectTypeRepository.lockForSet(actor, meta.typeId());
		if (!meta.id().isEmpty()) {
			var current = this.jooqSavedObjectSetRepository.detail(actor, meta.id(), 0);
			if (!current.summary().typeId().equalsIgnoreCase(meta.typeId()))
				throw invalid();
		}
		var value = validate(actor, input);
		String id = this.jooqSavedObjectSetRepository.save(actor, value);
		LOG.info("保存对象集合 setId={} kind={} version={}", id, meta.kind(), meta.version() + 1);
		return detail(actor, id, 0);
	}

	/**
	 * @param actor 当前负责人
	 * @param input 待绑定的查询条件或固定清单
	 * @return 动态查询从第一页开始，固定集合只保存成员
	 */
	private SavedObjectSetDTO validate(AuthenticatedIdentity actor, SavedObjectSetDTO input) {
		var meta = input.summary();
		var query = input.query();
		if ("DYNAMIC".equals(meta.kind())) {
			if (!input.ids().isEmpty() || query.expression().stream().anyMatch(step -> step.ids() != null))
				throw invalid();
			var valid = this.objectExplorerService.savedQuery(actor, meta.typeId(), query);
			var dynamic = new ObjectQueryDTO(valid.search(), valid.filters(), valid.sort(), valid.descending(), 1,
					valid.pageSize(), valid.expression(), valid.keyword());
			return new SavedObjectSetDTO(meta, dynamic, List.of());
		}
		if (!"STATIC".equals(meta.kind()) || input.ids().isEmpty() || input.ids().size() > 200
				|| !query.search().isEmpty() || !query.keyword().isEmpty() || !query.filters().isEmpty()
				|| !query.expression().isEmpty() || !query.sort().isEmpty())
			throw invalid();
		var ids = input.ids().stream().map(UuidIdentifier::normalize).distinct().toList();
		if (ids.size() != input.ids().size()
				|| this.objectExplorerService.visibleMembers(actor, meta.typeId(), ids).size() != ids.size())
			throw invalid();
		return new SavedObjectSetDTO(meta, null, ids);
	}

	/**
	 * @param actor 本人身份
	 * @param id 集合标识
	 * @param version 当前版本
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		// 撤权后仍允许清理本人的集合。reserve 按签发者和集合所有者加锁，不读取成员。
		this.jooqSavedObjectSetRepository.reserve(actor, id);
		if (this.references.stream().anyMatch(r -> r.usesSavedSet(actor, id))) {
			LOG.warn("集合仍被应用或自动化引用 setId={}", id);
			throw new BusinessException(409, "OBJECT_SET_IN_USE", "请先解除已发布应用或已启用自动化中的集合引用");
		}
		this.jooqSavedObjectSetRepository.delete(actor, id, version);
		LOG.info("移除个人集合 setId={} version={}", id, version);
	}

	/**
	 * @return 对外统一的输入错误，不区分无权访问的成员和不存在的成员
	 */
	private BusinessException invalid() {
		LOG.warn("对象集合定义或成员范围无效");
		return new BusinessException(422, "INVALID_OBJECT_SET", "请检查集合版本、类型和筛选条件，固定集合须选择 1 至 200 个不同的有效对象");
	}

}
