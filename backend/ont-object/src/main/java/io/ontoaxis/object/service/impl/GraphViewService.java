package io.ontoaxis.object.service.impl;

import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.GraphViewDTO;
import io.ontoaxis.object.repository.impl.JooqGraphQueryRepository;
import io.ontoaxis.object.repository.impl.JooqGraphViewRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 视图只保留查询条件，每次读取按当前身份重新核对路径，不复用历史查询结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class GraphViewService {

	private final ObjectSecurityService security;

	private static final SafeLogger LOG = SafeLogger.getLogger(GraphViewService.class);

	private final GraphQueryService graphQueryService;

	private final JooqGraphViewRepository jooqGraphViewRepository;

	private final JooqGraphQueryRepository jooqGraphQueryRepository;

	/**
	 * @param graphQueryService 起点、路径与终点范围校验
	 * @param jooqGraphViewRepository 个人查询配置
	 * @param security 对象端点授权
	 * @param jooqGraphQueryRepository 查询配置的批量授权复核
	 */
	public GraphViewService(GraphQueryService graphQueryService, JooqGraphViewRepository jooqGraphViewRepository,
			JooqGraphQueryRepository jooqGraphQueryRepository, ObjectSecurityService security) {
		this.security = security;
		this.graphQueryService = graphQueryService;
		this.jooqGraphViewRepository = jooqGraphViewRepository;
		this.jooqGraphQueryRepository = jooqGraphQueryRepository;
	}

	/**
	 * 同一快照批量复核当前权限。失效视图保留个人配置的删除入口，隐藏路径和筛选条件。
	 * @param actor 当前身份
	 * @param startId 起点对象标识
	 * @return 本人保存的视图，失效时查询条件为空
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<GraphViewDTO> list(AuthenticatedIdentity actor, String startId) {
		var views = this.jooqGraphViewRepository.list(actor, startId);
		if (views.isEmpty())
			return views;
		var available = this.jooqGraphQueryRepository.accessibleViews(actor, startId, views,
				security.authorized(actor));
		LOG.debug("查询图分析视图 count={} available={}", views.size(), available.size());
		return views.stream()
			.map(view -> available.contains(view.id()) ? view
					: new GraphViewDTO(view.id(), view.name(), null, view.table(), view.audit()))
			.toList();
	}

	/**
	 * @param actor 创建人
	 * @param name 同起点下的自定义名称
	 * @param query 已填写的关系查询条件
	 * @param table 是否以表格展示
	 * @return 新增的查询配置
	 */
	@Transactional
	public GraphViewDTO create(AuthenticatedIdentity actor, String name, GraphQueryDTO query, boolean table) {
		if (name == null || name.isBlank() || name.length() > 80 || name.indexOf(0) >= 0)
			throw new BusinessException(422, "GRAPH_VIEW_NAME", "视图名称应为 1 至 80 个字符");
		if (!query.search().isBlank() && !query.targetId().isEmpty())
			throw new BusinessException(422, "GRAPH_VIEW_TARGET", "终点关键词和指定终点不能同时使用");
		var normalized = new GraphQueryDTO(UuidIdentifier.normalize(query.startId()),
				query.linkTypeIds().stream().map(UuidIdentifier::normalize).toList(), query.reverse(), query.page(),
				query.pageSize(), query.search().strip(),
				query.targetId().isEmpty() ? "" : UuidIdentifier.normalize(query.targetId()));
		this.graphQueryService.validate(actor, normalized);
		var view = this.jooqGraphViewRepository.create(actor, name.strip(), normalized, table);
		LOG.info("保存图分析视图 viewId={} hops={} table={}", view.id(), query.linkTypeIds().size(), table);
		return view;
	}

	/**
	 * 按所有权删除个人配置，即使关联已失效也不读取原业务结果。
	 * @param actor 当前负责人
	 * @param id 个人配置标识
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id) {
		this.jooqGraphViewRepository.delete(actor, id);
		LOG.info("删除图分析视图 viewId={}", id);
	}

}
