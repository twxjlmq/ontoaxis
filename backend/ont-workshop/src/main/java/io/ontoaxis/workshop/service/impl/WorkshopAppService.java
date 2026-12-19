package io.ontoaxis.workshop.service.impl;

import java.util.HashSet;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.service.PublicationTargets;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopDetailDTO;
import io.ontoaxis.workshop.dto.WorkshopSummaryDTO;
import io.ontoaxis.workshop.repository.impl.JooqWorkshopAppRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应用工作区生命周期。发布和回退在同一事务检查版本、校验依赖并追加快照，运行仅读取已生效快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class WorkshopAppService {

	private static final SafeLogger LOG = SafeLogger.getLogger(WorkshopAppService.class);

	private final JooqWorkshopAppRepository jooqWorkshopAppRepository;

	private final WorkshopBindingService workshopBindingService;

	private final PublicationTargets publicationTargets;

	/**
	 * @param jooqWorkshopAppRepository 应用及发布快照
	 * @param workshopBindingService 依赖的可信校验入口
	 * @param publicationTargets 发布前的目标预留
	 */
	public WorkshopAppService(JooqWorkshopAppRepository jooqWorkshopAppRepository,
			WorkshopBindingService workshopBindingService, PublicationTargets publicationTargets) {
		this.publicationTargets = publicationTargets;
		this.jooqWorkshopAppRepository = jooqWorkshopAppRepository;
		this.workshopBindingService = workshopBindingService;
	}

	/**
	 * @param actor 工作区主体
	 * @param query 名称或说明关键字
	 * @param page 页码
	 * @param pageSize 每页数量
	 * @return 可见应用和对应总数
	 */
	public AccessPage<WorkshopSummaryDTO> list(AuthenticatedIdentity actor, String query, int page, int pageSize) {
		PageRequest.validateSearch(query, page, pageSize);
		if (query.indexOf(0) >= 0)
			throw invalid("搜索关键字不能包含空字符");
		LOG.trace("分页搜索应用 page={} pageSize={}", page, pageSize);
		return this.jooqWorkshopAppRepository.findApps(actor, query.strip(), page, pageSize);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @param release 指定发布序号，零为工作定义
	 * @return 可见的定义和审计信息
	 */
	public WorkshopDetailDTO detail(AuthenticatedIdentity actor, String id, long release) {
		if (release < 0)
			throw invalid("发布序号不能小于零");
		return release == 0 ? this.jooqWorkshopAppRepository.getDraft(actor, id)
				: this.jooqWorkshopAppRepository.getRelease(actor, id, release);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @return 当前发布的定义，不存在时拒绝访问
	 */
	public WorkshopDetailDTO loadPublishedApp(AuthenticatedIdentity actor, String id) {
		WorkshopDetailDTO app = this.jooqWorkshopAppRepository.getRelease(actor, id, 0);
		LOG.debug("读取已发布应用 appId={} release={}", id, app.summary().release());
		return app;
	}

	/**
	 * @param actor 工作区主体
	 * @param version 新建必须为零
	 * @param definition 草稿内容
	 * @return 创建的独立草稿
	 */
	@Transactional
	public WorkshopDetailDTO create(AuthenticatedIdentity actor, long version, WorkshopDefinitionDTO definition) {
		if (version != 0)
			throw invalid("新建应用的版本应为零");
		WorkshopDefinitionValidator.validate(definition);
		String id = this.jooqWorkshopAppRepository.insert(actor, definition);
		LOG.info("新建应用草稿 appId={} version=1", id);
		return detail(actor, id, 0);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @param version 编辑前的工作版本
	 * @param definition 最新草稿内容
	 * @return 最新工作定义
	 */
	@Transactional
	public WorkshopDetailDTO update(AuthenticatedIdentity actor, String id, long version,
			WorkshopDefinitionDTO definition) {
		WorkshopDetailDTO current = expected(actor, id, version);
		if (current.definition().equals(definition)) {
			LOG.debug("应用草稿无变化 appId={} version={}", id, version);
			return current;
		}
		WorkshopDefinitionValidator.validate(definition);
		this.jooqWorkshopAppRepository.update(actor, id, version, definition);
		LOG.info("保存应用草稿 appId={} version={}", id, version + 1);
		return detail(actor, id, 0);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 源应用标识
	 * @param version 源工作版本
	 * @return 当前工作定义的独立副本，不复制历史版本
	 */
	@Transactional
	public WorkshopDetailDTO copy(AuthenticatedIdentity actor, String id, long version) {
		WorkshopDefinitionDTO source = expected(actor, id, version).definition();
		String name = source.name();
		String prefix = name.length() <= 95 ? name
				: name.substring(0, Character.isHighSurrogate(name.charAt(94)) ? 94 : 95);
		WorkshopDefinitionDTO copy = new WorkshopDefinitionDTO(prefix + "（副本）", source.description(),
				source.variables(), source.pages());
		String target = this.jooqWorkshopAppRepository.insert(actor, copy);
		LOG.info("复制应用 sourceId={} version={} targetId={}", id, version, target);
		return detail(actor, target, 0);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @param version 当前工作版本
	 * @return 发布后的工作定义
	 */
	@Transactional
	public WorkshopDetailDTO publish(AuthenticatedIdentity actor, String id, long version) {
		WorkshopDetailDTO draft = expected(actor, id, version);
		if (!draft.summary().changed())
			throw new BusinessException(409, "WORKSHOP_UNCHANGED", "没有待发布的更改");
		return publishSnapshot(actor, draft, draft.definition(), 0);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @param version 当前工作版本
	 * @param release 要重新发布的历史版本
	 * @return 保留的工作定义及更新后的发布序号
	 */
	@Transactional
	public WorkshopDetailDTO rollback(AuthenticatedIdentity actor, String id, long version, long release) {
		WorkshopDetailDTO draft = expected(actor, id, version);
		if (release < 1 || release >= draft.summary().release())
			throw invalid("请选择早于当前发布的版本");
		WorkshopDefinitionDTO snapshot = detail(actor, id, release).definition();
		return publishSnapshot(actor, draft, snapshot, release);
	}

	/**
	 * 校验后按工作版本原子切换，期间若工作定义变化，仓储拒绝陈旧写入。
	 * @param actor 发布人
	 * @param draft 当前草稿及工作版本
	 * @param snapshot 要发布的定义
	 * @param restoredFrom 回退源，零表示常规发布
	 * @return 发布后的工作定义
	 */
	private WorkshopDetailDTO publishSnapshot(AuthenticatedIdentity actor, WorkshopDetailDTO draft,
			WorkshopDefinitionDTO snapshot, long restoredFrom) {
		WorkshopSummaryDTO summary = draft.summary();
		LOG.debug("检查应用发布依赖 appId={} version={} restoredFrom={}", summary.id(), summary.version(), restoredFrom);
		WorkshopDefinitionValidator.validate(snapshot);
		// 先锁定当前主体的引用目标，再检查动作版本与属性可见性，避免校验和发布之间发生变更。
		Set<String> actions = new HashSet<>();
		Set<String> types = new HashSet<>();
		snapshot.variables()
			.stream()
			.filter(variable -> "OBJECT_SET".equals(variable.kind()) && !variable.typeId().isBlank())
			.forEach(variable -> types.add(variable.typeId()));
		snapshot.pages()
			.stream()
			.flatMap(page -> page.sections().stream())
			.flatMap(section -> section.widgets().stream())
			.filter(widget -> "ACTION".equals(widget.kind()) && !widget.refId().isBlank())
			.forEach(widget -> actions.add(widget.refId()));
		this.publicationTargets.reserve(actor, actions, types);
		this.workshopBindingService.validate(actor, snapshot);
		this.jooqWorkshopAppRepository.publish(actor, summary, snapshot, restoredFrom);
		LOG.info("切换应用发布版本 appId={} release={} restoredFrom={}", summary.id(), summary.release() + 1, restoredFrom);
		return detail(actor, summary.id(), 0);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @param version 当前工作版本
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		expected(actor, id, version);
		this.jooqWorkshopAppRepository.delete(actor, id, version);
		LOG.info("删除应用 appId={} version={}", id, version);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @param version 预期工作版本
	 * @return 更新候选版本
	 */
	private WorkshopDetailDTO expected(AuthenticatedIdentity actor, String id, long version) {
		WorkshopDetailDTO draft = detail(actor, id, 0);
		if (draft.summary().version() != version) {
			LOG.warn("应用版本冲突 appId={} expected={} actual={}", id, version, draft.summary().version());
			throw new BusinessException(409, "WORKSHOP_CONFLICT", "应用已变更，请刷新后重试");
		}
		return draft;
	}

	/**
	 * @param message 不包含请求参数的提示
	 * @return 应用参数不合法
	 */
	private BusinessException invalid(String message) {
		return new BusinessException(422, "WORKSHOP_INVALID", message);
	}

}
