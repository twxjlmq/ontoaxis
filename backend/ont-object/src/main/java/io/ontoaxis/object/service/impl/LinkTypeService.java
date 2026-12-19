package io.ontoaxis.object.service.impl;

import java.util.Set;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.LinkDefinitionDTO;
import io.ontoaxis.object.dto.LinkTypeDTO;
import io.ontoaxis.object.repository.impl.JooqLinkTypeRepository;
import io.ontoaxis.object.service.LinkTypeReader;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 维护关联定义及其数据集引用，对两端对象模型使用一致的有序锁。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LinkTypeService implements LinkTypeReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(LinkTypeService.class);

	private final JooqLinkTypeRepository jooqLinkTypeRepository;

	private final DatasetService datasetService;

	private final LinkMappingService linkMappingService;

	private final ObjectSecurityService objectSecurityService;

	/**
	 * 与对象映射共用数据集版本引用契约。
	 * @param jooqLinkTypeRepository 类型目录及引用锁
	 * @param datasetService 数据集读取和版本保留契约
	 * @param linkMappingService 端点和列映射解析器
	 * @param objectSecurityService 关联两端的对象读取授权
	 */
	public LinkTypeService(JooqLinkTypeRepository jooqLinkTypeRepository, DatasetService datasetService,
			LinkMappingService linkMappingService, ObjectSecurityService objectSecurityService) {
		this.objectSecurityService = objectSecurityService;
		this.jooqLinkTypeRepository = jooqLinkTypeRepository;
		this.datasetService = datasetService;
		this.linkMappingService = linkMappingService;
	}

	/**
	 * 搜索当前负责人定义的正向和反向关联名称。
	 * @param actor 可信入口解析的负责人
	 * @param query 类型名、端点或 API 名称关键字
	 * @param outgoingOnly 是否仅查询作为来源端的记录
	 * @param objectTypeId 按端点类型过滤，空串查询全部
	 * @param page 从一开始的页码
	 * @param size 每页条数
	 * @return 当前页与同范围总量
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<LinkTypeDTO> list(AuthenticatedIdentity actor, String query, String objectTypeId,
			boolean outgoingOnly, int page, int size) {
		PageRequest.validateSearch(query, page, size);
		if (outgoingOnly && objectTypeId.isBlank())
			throw invalid("请指定来源对象类型");
		return jooqLinkTypeRepository.list(actor, query.strip(), objectTypeId, outgoingOnly, page, size);
	}

	/**
	 * 读取当前或历史定义，不触发同步。
	 * @param actor 可信入口解析的负责人
	 * @param id 类型标识
	 * @param release 固定的关联类型版本
	 * @return 请求的关联类型版本
	 */
	@Override
	public LinkTypeDTO detail(AuthenticatedIdentity actor, String id, long release) {
		return release == 0 ? jooqLinkTypeRepository.loadLinkType(actor, id, false)
				: jooqLinkTypeRepository.historical(actor, id, release);
	}

	/**
	 * 原子验证和发布。既有边不能因改动端点或比较范围而被批量重新解释。
	 * @param actor 可信入口解析的负责人
	 * @param id 类型标识，新建时可为空
	 * @param version 期望版本，创建时为零
	 * @param definition 实际生效的双向定义及映射
	 * @return 已提交的关联类型版本
	 */
	@Transactional
	public LinkTypeDTO save(AuthenticatedIdentity actor, String id, long version, LinkDefinitionDTO definition) {
		if ((id == null) != (version == 0))
			throw invalid("新建版本须为零，修改须指定当前版本");
		if (id != null) {
			var prior = jooqLinkTypeRepository.loadLinkType(actor, id, true);
			if (prior.version() != version)
				throw new BusinessException(409, "LINK_CONFLICT", "关联类型已变更，请刷新后重试");
			if (jooqLinkTypeRepository.hasInstances(id) && !compatible(prior.definition(), definition))
				throw invalid("已有实例后不能改动 API 名称、端点、基数、匹配字段或数据集版本");
		}
		jooqLinkTypeRepository.lockEndpoints(actor, definition);
		linkMappingService.resolve(actor, definition);
		String key = id == null ? UUID.randomUUID().toString() : id;
		jooqLinkTypeRepository.write(actor, key, version, definition);
		if ("DATASET".equals(definition.mode()))
			datasetService.retain(actor, definition.datasetId(), definition.revision(), key, definition.code(),
					version + 1);
		else if (id != null)
			datasetService.release(actor, key);
		LOG.info("保存关联类型 typeId={} release={} mode={}", key, version + 1, definition.mode());
		return jooqLinkTypeRepository.loadLinkType(actor, key, false);
	}

	/**
	 * 删除与数据集解除引用同事务完成，防止残留引用。
	 * @param actor 可信入口解析的负责人
	 * @param id 当前资源标识
	 * @param version 期望版本，创建时为零
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		var type = jooqLinkTypeRepository.loadLinkType(actor, id, true);
		jooqLinkTypeRepository.remove(actor, id, version);
		if ("DATASET".equals(type.definition().mode()))
			datasetService.release(actor, id);
		LOG.info("移除关联类型 typeId={} release={}", id, version);
	}

	/**
	 * 已有事实的类型只允许兼容演进，避免缩小范围导致批量解除。
	 * @param prior 已有的映射
	 * @param next 本次拟发布的定义
	 * @return 身份及读取范围保持一致时为真
	 */
	private boolean compatible(LinkDefinitionDTO prior, LinkDefinitionDTO next) {
		return prior.sourceTypeId().equals(next.sourceTypeId()) && prior.targetTypeId().equals(next.targetTypeId())
				&& prior.code().equals(next.code()) && prior.cardinality().equals(next.cardinality())
				&& prior.mode().equals(next.mode()) && prior.sourceField().equals(next.sourceField())
				&& prior.targetField().equals(next.targetField()) && prior.datasetId().equals(next.datasetId())
				&& prior.revision() == next.revision();
	}

	/**
	 * 拒绝非法映射，仅记录可公开的原因。
	 * @param reason 可公开的拒绝原因
	 * @return 供调用方处理的校验异常
	 */
	private BusinessException invalid(String reason) {
		LOG.warn("拒绝不兼容关联变更 reason={}", reason);
		return new BusinessException(422, "INVALID_LINK_DEFINITION", reason);
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<LinkTypeDTO> browse(AuthenticatedIdentity actor, String typeId, Set<String> linkIds,
			Set<String> objectTypes, int page, int size) {
		PageRequest.validateSearch("", page, size);
		return this.jooqLinkTypeRepository.browse(actor, typeId, linkIds, objectTypes, page, size,
				this.objectSecurityService.shared(actor));
	}

}
