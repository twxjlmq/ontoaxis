package io.ontoaxis.dataset.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.dto.DatasetDefinitionDTO;
import io.ontoaxis.dataset.dto.DatasetFieldDTO;
import io.ontoaxis.dataset.dto.DatasetSummaryDTO;
import io.ontoaxis.dataset.repository.DatasetRepository;
import io.ontoaxis.pipeline.dto.PipelineDeploymentDTO;
import io.ontoaxis.pipeline.service.PipelineService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在远程验证完成后，以目录版本为并发条件更新当前引用。版本插入和目录切换共用一次 PostgreSQL 事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DatasetPublicationService {

	private final DatasetRepository repository;

	private static final SafeLogger LOG = SafeLogger.getLogger(DatasetPublicationService.class);

	private final PipelineService pipelines;

	public DatasetPublicationService(DatasetRepository repository, PipelineService pipelines) {
		this.repository = repository;
		this.pipelines = pipelines;
	}

	/**
	 * 先锁定管道，再按稳定节点更新输出。任一输出不兼容时全部回滚。
	 * @param actor 操作者
	 * @param deployment 已校验的图版本及全部输出
	 * @return 按输出节点顺序返回本次部署的全部数据集
	 */
	@Transactional
	public List<DatasetSummaryDTO> deploy(AuthenticatedIdentity actor, PipelineDeploymentDTO deployment) {
		this.pipelines.deploy(actor, deployment);
		var active = new HashMap<String, DatasetSummaryDTO>();
		String flowId = deployment.outputs().getFirst().plan().flowId();
		for (var item : this.repository.outputs(actor, flowId))
			active.put(item.outputId(), item);
		var results = new ArrayList<DatasetSummaryDTO>();
		for (var output : deployment.outputs()) {
			var current = active.remove(output.plan().outputId());
			results.add(publishOutput(actor, output, current));
		}
		for (var old : active.values())
			this.repository.detachOutput(actor, old.id(), old.version());
		LOG.info("管道输出已写入，等待事务提交 flowId={} outputs={} detached={}", flowId, deployment.outputs().size(), active.size());
		return results;
	}

	/**
	 * @param actor 数据集负责人
	 * @param output 已完成来源和结构校验的输出
	 * @param current 相同输出节点上次绑定的目录，首次部署时为空
	 * @return 继承字段业务口径的新版本摘要
	 */
	private DatasetSummaryDTO publishOutput(AuthenticatedIdentity actor, PipelineDeploymentDTO.Output output,
			DatasetSummaryDTO current) {
		var plan = output.plan();
		if (current == null) {
			var fields = plan.fields().stream().map(f -> defaultField(f.name())).toList();
			var value = new DatasetDefinitionDTO(output.name(), "", "", "", plan, fields);
			return persistDatasetRevision(actor, null, 0, value);
		}
		var previous = this.repository.definition(current.id(), current.currentVersion());
		List<DatasetFieldDTO> fields = plan.fields()
			.stream()
			.map(f -> previous.fields()
				.stream()
				.filter(old -> old.name().equals(f.name()))
				.findFirst()
				.orElseGet(() -> defaultField(f.name())))
			.toList();
		var value = new DatasetDefinitionDTO(output.name(), previous.category(), previous.grain(),
				previous.description(), plan, fields);
		return persistDatasetRevision(actor, current.id(), current.version(), value);
	}

	private DatasetFieldDTO defaultField(String name) {
		return new DatasetFieldDTO(name, name, "", "", false, false);
	}

	/** 部署必须保留字段契约，粒度或已部署字段语义发生不兼容变化时提示另建数据集。 */
	@Transactional
	public DatasetSummaryDTO update(AuthenticatedIdentity actor, String id, long version, DatasetDefinitionDTO value) {
		return persistDatasetRevision(actor, id, version, value);
	}

	private DatasetSummaryDTO persistDatasetRevision(AuthenticatedIdentity actor, String id, long version,
			DatasetDefinitionDTO value) {
		long revision = 1;
		String target = id;
		if (id == null) {
			target = UUID.randomUUID().toString();
			this.repository.insertManifest(actor, target, value);
		}
		else {
			var current = this.repository.get(actor, id);
			if (current.version() != version)
				throw new BusinessException(409, "STALE_DATASET", "数据集已变化，请刷新后重试");
			revision = current.latestVersion() + 1;
			var previous = this.repository.definition(id, current.currentVersion());
			compatible(previous, value);
			this.repository.switchVersion(actor, id, version, revision, value);
		}
		this.repository.insertDefinition(actor, target, revision, value);
		LOG.info("保存数据集定义 datasetId={} revision={} flowId={} release={}", target, revision, value.plan().flowId(),
				value.plan().release());
		return this.repository.get(actor, target);
	}

	private void compatible(DatasetDefinitionDTO previous, DatasetDefinitionDTO next) {
		if (!previous.grain().isBlank() && !previous.grain().equals(next.grain()))
			throw incompatible();
		for (var field : previous.plan().fields()) {
			if (next.plan()
				.fields()
				.stream()
				.noneMatch(f -> f.name().equals(field.name()) && f.type().equals(field.type())))
				throw incompatible();
		}
		for (DatasetFieldDTO old : previous.fields()) {
			if (next.fields()
				.stream()
				.noneMatch(f -> f.name().equals(old.name()) && (old.unit().isBlank() || f.unit().equals(old.unit()))
						&& (old.timeBasis().isBlank() || f.timeBasis().equals(old.timeBasis()))
						&& (!old.required() || f.required()) && (!old.unique() || f.unique())))
				throw incompatible();
		}
	}

	private BusinessException incompatible() {
		return new BusinessException(409, "INCOMPATIBLE_DEFINITION", "粒度、字段类型、约束或口径不兼容，请保留原字段或另建数据集");
	}

	/** 锁定后检查所有版本的引用。新映射登记和执行登记必须等待删除完成。 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		this.repository.lockActive(actor, id);
		if (!this.repository.mappings(id, 0).isEmpty()) {
			LOG.warn("删除数据集被对象映射阻止 datasetId={} version={}", id, version);
			throw new BusinessException(409, "DATASET_IN_USE", "存在生效的对象映射，请先检查对象类型的数据来源");
		}
		this.repository.delete(actor, id, version);
		LOG.info("受理删除数据集 datasetId={} version={}", id, version);
	}

}
