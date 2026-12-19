package io.ontoaxis.object.service.impl;

import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeDetailDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 一次性保存对象类型版本及当前引用。先按固定顺序锁定类型再登记数据集，失败时回滚全部变更。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectTypePublicationService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectTypePublicationService.class);

	private final JooqObjectTypeRepository objectTypeRepository;

	private final DatasetService datasetService;

	/** 数据集引用只经拥有模块服务登记。 */
	public ObjectTypePublicationService(JooqObjectTypeRepository objectTypeRepository, DatasetService datasetService) {
		this.objectTypeRepository = objectTypeRepository;
		this.datasetService = datasetService;
	}

	/** 首次保存分配新标识，更改保存时锁定关联类型，避免并发引用悬空。 */
	@Transactional
	public ObjectTypeDetailDTO save(AuthenticatedIdentity actor, String id, long version,
			ObjectTypeDefinitionDTO definition, String schema) {
		this.objectTypeRepository.checkTargets(actor, id, definition, true);
		if (id != null) {
			ObjectTypeSummaryDTO current = this.objectTypeRepository.loadTypeSummary(actor, id);
			if (current.version() != version)
				throw new BusinessException(409, "STALE_OBJECT_TYPE", "对象类型已变更，请刷新后重试");
			// 试跑期间可能新建入边。只在目标行上锁后决定是否可以重设实验类型的契约。
			if ("EXPERIMENTAL".equals(current.status()) && this.objectTypeRepository.needsStableContract(id))
				ObjectTypeCompatibilityUtils.check(this.objectTypeRepository.definition(current, version), definition);
		}
		String key = id == null ? UUID.randomUUID().toString() : id;
		long release = version + 1;
		this.objectTypeRepository.write(actor, key, version, definition, schema);
		this.objectTypeRepository.replaceReferences(actor, key, release, definition);
		if (definition.datasetId().isBlank()) {
			if (id != null)
				this.datasetService.release(actor, key);
		}
		else
			this.datasetService.retain(actor, definition.datasetId(), definition.revision(), key, definition.code(),
					release);
		LOG.info("受理保存对象类型 typeId={} version={} revision={}", key, release, definition.revision());
		ObjectTypeSummaryDTO type = this.objectTypeRepository.loadTypeSummary(actor, key);
		return new ObjectTypeDetailDTO(type, release, definition, this.objectTypeRepository.versions(type),
				this.objectTypeRepository.references(actor, key));
	}

}
