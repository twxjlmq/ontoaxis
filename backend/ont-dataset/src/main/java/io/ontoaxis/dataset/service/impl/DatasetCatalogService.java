package io.ontoaxis.dataset.service.impl;

import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetDefinitionDTO;
import io.ontoaxis.dataset.dto.DatasetDetailDTO;
import io.ontoaxis.dataset.dto.DatasetPublishDTO;
import io.ontoaxis.dataset.dto.DatasetRunDTO;
import io.ontoaxis.dataset.dto.DatasetSummaryDTO;
import io.ontoaxis.dataset.repository.DatasetRepository;
import io.ontoaxis.pipeline.dto.PipelinePlanDTO;
import io.ontoaxis.pipeline.service.PipelineService;
import org.springframework.stereotype.Service;

/**
 * 本地目录与不可变定义的管理入口。源库不可用时仍能查询目录、版本和历史运行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DatasetCatalogService {

	private final DatasetRepository repository;

	private final PipelineService pipelines;

	private final DatasetPublicationService publications;

	public DatasetCatalogService(DatasetRepository repository, PipelineService pipelines,
			DatasetPublicationService publications) {
		this.repository = repository;
		this.pipelines = pipelines;
		this.publications = publications;
	}

	/** 搜索本人负责的数据集。 */
	public AccessPage<DatasetSummaryDTO> list(AuthenticatedIdentity actor, String query, int page, int size) {
		PageRequest.validateSearch(query, page, size);
		return this.repository.search(actor, query.strip(), page, size);
	}

	/** 版本为零时读取当前引用。 */
	public DatasetDetailDTO detail(AuthenticatedIdentity actor, String id, long revision) {
		var summary = this.repository.get(actor, id);
		long selected = revision == 0 ? summary.currentVersion() : revision;
		return new DatasetDetailDTO(summary, selected, this.repository.definition(id, selected),
				this.repository.versions(id));
	}

	/** 在短事务之外完成来源验证和查询编译。 */
	public List<DatasetSummaryDTO> deploy(AuthenticatedIdentity actor, String flowId, long version) {
		var deployment = this.pipelines.prepare(actor, flowId, version);
		deployment.outputs().forEach(output -> validatePlan(output.plan()));
		return this.publications.deploy(actor, deployment);
	}

	/** 根据负责人及稳定管道标识打开当前输出。 */
	public List<DatasetSummaryDTO> outputs(AuthenticatedIdentity actor, String flowId) {
		return this.repository.outputs(actor, flowId);
	}

	private void validatePlan(PipelinePlanDTO plan) {
		if (plan.fields().isEmpty() || plan.fields().size() > 256
				|| plan.fields()
					.stream()
					.map(f -> f.name().toLowerCase(java.util.Locale.ROOT))
					.distinct()
					.count() != plan.fields().size())
			throw invalid();
	}

	/** 编辑字段说明等元数据，禁止借此改写管道来源或回切历史规则。 */
	public DatasetSummaryDTO update(AuthenticatedIdentity actor, String id, DatasetPublishDTO input) {
		var current = detail(actor, id, 0);
		var plan = current.definition().plan();
		if (!plan.flowId().equals(input.flowId()) || plan.release() != input.release()
				|| current.summary().version() != input.version())
			throw new BusinessException(409, "STALE_DATASET", "数据集已更新，请重新打开");
		if (!current.definition().name().equals(input.name()) || input.grain() == null || input.grain().length() > 300
				|| input.category() == null || input.category().length() > 80 || input.description() == null
				|| input.description().length() > 1000 || input.fields() == null)
			throw invalid();
		if (input.fields().size() != plan.fields().size())
			throw invalid();
		for (int i = 0; i < input.fields().size(); i++) {
			var f = input.fields().get(i);
			if (f == null || !plan.fields().get(i).name().equals(f.name()) || !valid(f.meaning(), 200)
					|| f.unit() == null || f.unit().length() > 40 || f.timeBasis() == null
					|| f.timeBasis().length() > 100)
				throw invalid();
		}
		var definition = new DatasetDefinitionDTO(input.name().strip(), input.category().strip(), input.grain().strip(),
				input.description().strip(), plan, List.copyOf(input.fields()));
		return this.publications.update(actor, id, input.version(), definition);
	}

	private boolean valid(String value, int max) {
		return value != null && !value.isBlank() && value.length() <= max;
	}

	private BusinessException invalid() {
		return new BusinessException(422, "INVALID_DATASET", "请检查名称、分类、行粒度、管道版本和每一列的字段定义");
	}

	/** 移除无下游引用和活动读取的数据集。 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		this.publications.delete(actor, id, version);
	}

	/** 在负责人范围内查看固定版本映射，包含各历史版本仍在使用的引用。 */
	public List<String> mappings(AuthenticatedIdentity actor, String id) {
		return this.repository.mappings(this.repository.get(actor, id).id(), 0);
	}

	/** 仅返回当前负责人的受控运行摘要。 */
	public List<DatasetRunDTO> runs(AuthenticatedIdentity actor, String id) {
		return this.repository.runs(this.repository.get(actor, id).id());
	}

}
