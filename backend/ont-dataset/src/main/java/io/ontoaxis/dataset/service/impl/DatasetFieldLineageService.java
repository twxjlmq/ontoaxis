package io.ontoaxis.dataset.service.impl;

import java.util.List;
import java.util.stream.Collectors;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.dto.DatasetFieldLineageDTO;
import io.ontoaxis.pipeline.dto.FlowFieldDTO;
import io.ontoaxis.pipeline.service.FlowFieldLineageReader;
import org.springframework.stereotype.Service;

/**
 * 按用户选定的历史定义定位固定发布版本，避免当前草稿或其他输出改变来源。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DatasetFieldLineageService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DatasetFieldLineageService.class);

	private final DatasetCatalogService datasetCatalogService;

	private final FlowFieldLineageReader flowFieldLineageReader;

	/**
	 * 组合目录中的发布快照和管道的字段依赖分析能力。
	 * @param datasetCatalogService 数据集版本查询
	 * @param flowFieldLineageReader 已发布规则依赖分析
	 */
	public DatasetFieldLineageService(DatasetCatalogService datasetCatalogService,
			FlowFieldLineageReader flowFieldLineageReader) {
		this.datasetCatalogService = datasetCatalogService;
		this.flowFieldLineageReader = flowFieldLineageReader;
	}

	/**
	 * 按固定发布计划追溯输出字段，并用同一计划中的列类型补齐结果。
	 * @param actor 负责人
	 * @param id 数据集标识
	 * @param revision 已发布的修订号，从一开始
	 * @return 按部署顺序排列的字段来源
	 * @throws BusinessException 修订无效或当前身份无法访问数据集及其依赖
	 */
	public List<DatasetFieldLineageDTO> trace(AuthenticatedIdentity actor, String id, long revision) {
		if (revision < 1)
			throw new BusinessException(422, "DATASET_REVISION_REQUIRED", "请选择需要追溯的数据集版本");
		var plan = this.datasetCatalogService.detail(actor, id, revision).definition().plan();
		var types = plan.fields().stream().collect(Collectors.toMap(FlowFieldDTO::name, FlowFieldDTO::type));
		LOG.debug("追溯数据集字段 datasetId={} revision={} release={} fields={}", id, revision, plan.release(), types.size());
		return this.flowFieldLineageReader.trace(actor, plan)
			.stream()
			.map(row -> new DatasetFieldLineageDTO(types.get(row.field()), row))
			.toList();
	}

}
