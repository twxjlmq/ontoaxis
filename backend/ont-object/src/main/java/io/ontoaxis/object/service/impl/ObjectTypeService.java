package io.ontoaxis.object.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.ObjectMappingPreviewDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeDetailDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.dto.ObjectTypeVersionDTO;
import io.ontoaxis.object.enums.ObjectTypeStatus;
import io.ontoaxis.object.enums.ObjectTypeVisibility;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.service.PublishedAppReferences;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 先校验对象类型和试跑数据集映射，再通过事务服务一次性保存生效。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectTypeService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectTypeService.class);

	private final JooqObjectTypeRepository objectTypeRepository;

	private final ObjectMappingService objectMappingService;

	private final DatasetService datasetService;

	private final PublishedAppReferences publishedAppReferences;

	private final ObjectTypePublicationService objectTypePublicationService;

	/** 保存使用独立的服务代理，远程读取期间不持有本地事务。 */
	public ObjectTypeService(JooqObjectTypeRepository objectTypeRepository, ObjectMappingService objectMappingService,
			ObjectTypePublicationService objectTypePublicationService, DatasetService datasetService,
			PublishedAppReferences publishedAppReferences) {
		this.publishedAppReferences = publishedAppReferences;
		this.datasetService = datasetService;
		this.objectTypeRepository = objectTypeRepository;
		this.objectMappingService = objectMappingService;
		this.objectTypePublicationService = objectTypePublicationService;
	}

	/** 按负责人范围查询目录。 */
	public AccessPage<ObjectTypeSummaryDTO> list(AuthenticatedIdentity actor, String query, ObjectTypeStatus status,
			ObjectTypeVisibility visibility, int page, int size) {
		PageRequest.validateSearch(query, page, size);
		LOG.trace("查询对象类型目录 page={} size={}", page, size);
		return this.objectTypeRepository.search(actor, query.strip(), status == null ? "" : status.name(),
				visibility == null ? "" : visibility.name(), page, size);
	}

	/** 详情的并发版本、工作定义及历史必须来自同一数据库快照。 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ObjectTypeDetailDTO detail(AuthenticatedIdentity actor, String id, long release) {

		ObjectTypeSummaryDTO type = this.objectTypeRepository.loadTypeSummary(actor, id);
		long selected = release == 0 ? type.version() : release;
		ObjectTypeDefinitionDTO definition = this.objectTypeRepository.definition(type, selected);
		List<ObjectTypeVersionDTO> versions = this.objectTypeRepository.versions(type);
		List<String> references = this.objectTypeRepository.references(actor, id);
		return new ObjectTypeDetailDTO(type, selected, definition, versions, references);
	}

	/** 新建请求不携带已有版本。 */
	public ObjectTypeDetailDTO create(AuthenticatedIdentity actor, long version, ObjectTypeDefinitionDTO definition) {
		if (version != 0)
			throw new BusinessException(422, "INVALID_TYPE_VERSION", "新建类型版本必须为零");
		return saveObjectType(actor, null, version, definition);
	}

	/** 绑定、替换和移除数据集均由需来源功能权限的入口调用。 */
	public ObjectTypeDetailDTO update(AuthenticatedIdentity actor, String id, long version,
			ObjectTypeDefinitionDTO definition) {
		return edit(actor, id, version, definition, false);
	}

	/** 无来源入口只接受原来就没有绑定的类型，不能借此解除既有映射。 */
	public ObjectTypeDetailDTO updateStandalone(AuthenticatedIdentity actor, String id, long version,
			ObjectTypeDefinitionDTO definition) {
		return edit(actor, id, version, definition, true);
	}

	private ObjectTypeDetailDTO edit(AuthenticatedIdentity actor, String id, long version,
			ObjectTypeDefinitionDTO definition, boolean standalone) {
		ObjectTypeSummaryDTO type = this.objectTypeRepository.loadTypeSummary(actor, id);
		if (type.version() != version)
			throw new BusinessException(409, "STALE_OBJECT_TYPE", "对象类型已变更，请刷新后重试");
		ObjectTypeDefinitionDTO previous = this.objectTypeRepository.definition(type, version);
		if (standalone && (!previous.datasetId().isEmpty() || !definition.datasetId().isEmpty()))
			throw new BusinessException(422, "BOUND_OBJECT_TYPE", "已绑定数据集的类型必须通过来源映射入口修改");
		if (!"EXPERIMENTAL".equals(previous.status()))
			ObjectTypeCompatibilityUtils.check(previous, definition);
		return saveObjectType(actor, type.id(), version, definition);
	}

	private ObjectTypeDetailDTO saveObjectType(AuthenticatedIdentity actor, String id, long version,
			ObjectTypeDefinitionDTO definition) {
		LOG.debug("试跑待保存对象映射 typeId={} version={} revision={}", id, version, definition.revision());
		ObjectMappingPreviewDTO result = preview(actor, definition);
		if (!result.issues().isEmpty()) {
			LOG.warn("对象类型未通过映射检查 typeId={} version={} issues={}", id, version, result.issues().size());
			throw new BusinessException(422, "MAPPING_REJECTED", "映射未通过质量检查，请先预览并修正问题");
		}
		return this.objectTypePublicationService.save(actor, id, version, definition, result.schema());
	}

	/** 映射结果不写入实例或类型定义，保存时仍需重新试跑。 */
	public ObjectMappingPreviewDTO preview(AuthenticatedIdentity actor, ObjectTypeDefinitionDTO definition) {
		checkMetadata(definition);
		this.objectTypeRepository.checkTargets(actor, null, definition, false);
		return this.objectMappingService.preview(actor, definition);
	}

	private void checkMetadata(ObjectTypeDefinitionDTO definition) {
		Set<String> codes = new HashSet<>();
		for (ObjectPropertyDTO property : definition.properties()) {
			if (!codes.add(property.code().toLowerCase(Locale.ROOT)))
				throw new BusinessException(422, "DUPLICATE_PROPERTY", "属性编码不能重复，请检查 " + property.code());
		}
		if (definition.identity().size() != 1)
			throw new BusinessException(422, "INVALID_IDENTITY", "请选择唯一主键属性");
		if ("DEPRECATED".equals(definition.status())) {
			if (definition.deprecationReason().isBlank())
				throw new BusinessException(422, "MISSING_DEPRECATION_REASON", "请填写弃用原因");
			if (!definition.deprecationDate().isEmpty()) {
				try {
					LocalDate.parse(definition.deprecationDate());
				}
				catch (DateTimeParseException invalidDate) {
					throw new BusinessException(422, "INVALID_DEPRECATION_DATE", "请填写有效的弃用日期", invalidDate);
				}
			}
		}
		else if (!definition.deprecationReason().isEmpty() || !definition.deprecationDate().isEmpty()
				|| !definition.replacementId().isEmpty()) {
			throw new BusinessException(422, "INVALID_DEPRECATION", "仅弃用类型允许配置弃用信息");
		}
	}

	/** 先锁定待删除类型，阻止校验引用和删除之间产生新引用。 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		if ("ACTIVE".equals(this.objectTypeRepository.lockStatus(actor, id))) {
			LOG.warn("活跃对象类型不能删除 typeId={} version={}", id, version);
			throw new BusinessException(409, "ACTIVE_OBJECT_TYPE", "活跃类型不可删除，请先更改状态并保存");
		}
		List<String> references = this.objectTypeRepository.references(actor, id);
		if (!references.isEmpty()) {
			LOG.warn("删除对象类型被引用阻止 typeId={} version={} references={}", id, version, references.size());
			throw new BusinessException(409, "OBJECT_TYPE_REFERENCED", "对象类型仍被引用，请先处理 " + references.getFirst());
		}
		if (this.publishedAppReferences.usesObjectType(actor, id)) {
			LOG.warn("删除对象类型被已发布应用引用阻止 typeId={} version={}", id, version);
			throw new BusinessException(409, "OBJECT_TYPE_REFERENCED", "对象类型仍被已发布应用引用，请先调整应用");
		}
		this.objectTypeRepository.delete(actor, id, version);
		this.datasetService.release(actor, id);
		LOG.info("受理删除对象类型 typeId={} version={}", id, version);
	}

}
