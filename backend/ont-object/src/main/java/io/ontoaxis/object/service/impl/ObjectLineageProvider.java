package io.ontoaxis.object.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.ExecutionResourceProvider;
import io.ontoaxis.core.service.LineageProvider;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.ObjectFieldImpactDTO;
import io.ontoaxis.object.repository.impl.JooqObjectLineageRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 按对象模块各资源原有的读取权限组合依赖。类型不可见时，端点、动作和运行均不进入图中。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectLineageProvider implements LineageProvider, ExecutionResourceProvider {

	private static final Set<String> ACTION_EXECUTION_PERMISSIONS = Set.of("object:type:read", "object:instance:read",
			"object:link:read", "object:action:read");

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectLineageProvider.class);

	private final JooqObjectLineageRepository jooqObjectLineageRepository;

	private final DatasetService datasetService;

	/**
	 * 将对象端的可见依赖与数据集端的发布字段对应起来。
	 * @param jooqObjectLineageRepository 当前负责人可见的定义及运行事实
	 * @param datasetService 核验上游修订和字段范围
	 */
	public ObjectLineageProvider(JooqObjectLineageRepository jooqObjectLineageRepository,
			DatasetService datasetService) {
		this.jooqObjectLineageRepository = jooqObjectLineageRepository;
		this.datasetService = datasetService;
	}

	/**
	 * 在同一快照内核验数据集版本、字段名和可见对象定义，不读取实例或远程数据。
	 * @param actor 当前负责人
	 * @param datasetId 数据集标识
	 * @param revision 已发布的数据集版本
	 * @return 至多五百条当前有效的映射
	 * @throws BusinessException 标识或发布版本无效，或当前负责人无权读取指定版本
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<ObjectFieldImpactDTO> fieldImpacts(AuthenticatedIdentity actor, String datasetId, long revision) {
		if (revision < 1)
			throw new BusinessException(422, "INVALID_DATASET_REVISION", "请选择已发布的数据集版本");
		String id = UuidIdentifier.normalize(datasetId);
		var fields = this.datasetService.columns(actor, id, revision).stream().map(DatasetColumnDTO::name).toList();
		if (fields.isEmpty())
			return List.of();
		var impacts = this.jooqObjectLineageRepository.findFieldImpacts(actor, id, revision, fields);
		LOG.debug("读取字段下游对象属性 datasetId={} revision={} mappings={}", id, revision, impacts.size());
		return impacts;
	}

	@Override
	@Transactional(readOnly = true)
	public List<LineageNodeDTO> nodes(AuthenticatedIdentity actor, Set<String> permissions, int limit) {
		if (!permissions.contains("object:type:read") || limit <= 0)
			return List.of();
		boolean dataset = permissions.contains("dataset:definition:read");
		boolean instance = permissions.contains("object:instance:read");
		boolean link = instance && permissions.contains("object:link:read");
		var nodes = new ArrayList<>(this.jooqObjectLineageRepository.types(actor, dataset, limit));
		if (link && nodes.size() < limit)
			nodes.addAll(this.jooqObjectLineageRepository.links(actor, dataset, limit - nodes.size()));
		if (link && permissions.contains("object:action:read") && nodes.size() < limit)
			nodes.addAll(this.jooqObjectLineageRepository.actions(actor, limit - nodes.size()));
		if (instance && permissions.contains("object:set:read") && nodes.size() < limit)
			nodes.addAll(this.jooqObjectLineageRepository.sets(actor, limit - nodes.size()));
		if (permissions.contains("object:sync:read") && nodes.size() < limit)
			nodes.addAll(this.jooqObjectLineageRepository.sync(actor, false, dataset, limit - nodes.size()));
		if (link && nodes.size() < limit)
			nodes.addAll(this.jooqObjectLineageRepository.sync(actor, true, dataset, limit - nodes.size()));
		LOG.debug("汇总本体血缘 nodes={} limit={}", nodes.size(), limit);
		return List.copyOf(nodes);
	}

	@Override
	public Map<String, String> visibleExecutionNames(AuthenticatedIdentity actor, Set<String> permissions, String kind,
			List<String> ids) {
		if (!"ACTION".equals(kind) || ids.isEmpty() || !permissions.containsAll(ACTION_EXECUTION_PERMISSIONS))
			return Map.of();
		return this.jooqObjectLineageRepository.executionNames(actor, ids);
	}

}
