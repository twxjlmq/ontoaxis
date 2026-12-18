package io.ontoaxis.dataconnection.service.impl;

import java.util.Optional;

import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.OnlineDocumentContentDTO;
import io.ontoaxis.dataconnection.dto.OnlineDocumentRecordDTO;
import io.ontoaxis.dataconnection.dto.OnlineDocumentRequestDTO;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;
import io.ontoaxis.dataconnection.entity.OntDataSource;
import io.ontoaxis.dataconnection.entity.OntOnlineDocument;
import io.ontoaxis.dataconnection.entity.OntOnlineDocumentRecord;
import io.ontoaxis.dataconnection.repository.DataSourceRepository;
import io.ontoaxis.dataconnection.repository.OnlineDocumentRecordRepository;
import io.ontoaxis.dataconnection.repository.OnlineDocumentRepository;
import io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在线文档本地事务，归属、来源版本和正文版本均在写入时重新验证。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class OnlineDocumentService {

	private static final SafeLogger LOG = SafeLogger.getLogger(OnlineDocumentService.class);

	private final JpaSourceWriteRepository writes;

	private final Optional<DataSourceRepository> dataSourceRepository;

	private final Optional<OnlineDocumentRepository> onlineDocumentRepository;

	private final SourceVersionService sourceVersionService;

	private final Optional<OnlineDocumentRecordRepository> onlineDocumentRecordRepository;

	/**
	 * 与其他数据源服务一致，无数据库环境也可启动。
	 * @param sourceVersionService 内容版本归档
	 * @param dataSourceRepository 来源仓储
	 * @param onlineDocumentRepository 快照仓储
	 * @param onlineDocumentRecordRepository 同步记录仓储
	 * @param writes 接入资源写入仓储
	 */
	public OnlineDocumentService(Optional<DataSourceRepository> dataSourceRepository,
			Optional<OnlineDocumentRepository> onlineDocumentRepository,
			Optional<OnlineDocumentRecordRepository> onlineDocumentRecordRepository,
			SourceVersionService sourceVersionService, JpaSourceWriteRepository writes) {
		this.writes = writes;
		this.sourceVersionService = sourceVersionService;
		this.dataSourceRepository = dataSourceRepository;
		this.onlineDocumentRepository = onlineDocumentRepository;
		this.onlineDocumentRecordRepository = onlineDocumentRecordRepository;
	}

	/**
	 * 读取个人在线来源，网络访问前后均检查配置版本和可用性。
	 * @param actor 来源负责人
	 * @param id 来源标识
	 * @param version 当前配置版本
	 * @return 解密所需的绑定信息
	 */
	@Transactional(readOnly = true)
	public ResourceBindingDTO active(AuthenticatedIdentity actor, String id, long version) {
		return activeSource(actor, id, version, false).resourceBinding();
	}

	/**
	 * 记录发起同步前的快照版本，期间不持有数据库锁。
	 * @param actor 来源负责人
	 * @param id 来源标识
	 * @param version 当前配置版本
	 * @return 来源及快照版本
	 */
	@Transactional(readOnly = true)
	public OnlineDocumentRequestDTO prepare(AuthenticatedIdentity actor, String id, long version) {
		ResourceBindingDTO binding = activeSource(actor, id, version, false).resourceBinding();
		long revision = this.onlineDocumentRepository.orElseThrow(this::unavailable).revision(binding.id()).orElse(-1L);
		return new OnlineDocumentRequestDTO(binding, revision);
	}

	/**
	 * 仅返回当前配置的上次成功快照，网络故障时不依赖远端。
	 * @param actor 来源负责人
	 * @param id 来源标识
	 * @param version 当前配置版本
	 * @return 快照内容
	 */
	@Transactional(readOnly = true)
	public OnlineDocumentContentDTO snapshot(AuthenticatedIdentity actor, String id, long version) {
		OntDataSource source = activeSource(actor, id, version, false);
		return this.onlineDocumentRepository.orElseThrow(this::unavailable)
			.findBySourceIdAndSourceVersion(source.getId(), source.getContentVersion())
			.orElseThrow(() -> new BusinessException(404, "DOCUMENT_NOT_SYNCED", "当前配置尚无同步快照"))
			.view();
	}

	/**
	 * 按来源分页查看同步历史，无需读取文档和认证信息。
	 * @param actor 来源负责人
	 * @param id 来源标识
	 * @param page 从一开始的页码
	 * @param size 每页数量
	 * @return 记录摘要
	 */
	@Transactional(readOnly = true)
	public AccessPage<OnlineDocumentRecordDTO> history(AuthenticatedIdentity actor, String id, int page, int size) {
		String sourceId = source(actor, id, false).getId();
		Page<OntOnlineDocumentRecord> result = this.onlineDocumentRecordRepository.orElseThrow(this::unavailable)
			.findBySourceIdOrderBySyncedAtDescIdDesc(sourceId, PageRequest.of(page - 1, size));
		return new AccessPage<>(result.map(OntOnlineDocumentRecord::view).getContent(), result.getTotalElements());
	}

	/**
	 * 写入前以共享行锁防止来源并发换绑，快照乐观锁及唯一约束负责并发同步。
	 * @param actor 来源负责人
	 * @param request 同步开始时的绑定信息
	 * @param content 已验证正文
	 * @param scheduled 是否定时触发
	 * @param elapsedMs 远程耗时毫秒
	 * @return 与快照原子提交的同步摘要
	 */
	@Transactional
	public OnlineDocumentRecordDTO store(AuthenticatedIdentity actor, OnlineDocumentRequestDTO request,
			OnlineDocumentContentDTO content, boolean scheduled, long elapsedMs) {
		OntDataSource source = activeSource(actor, request.source().id(), request.source().version(), true);
		ResourceBindingDTO binding = source.resourceBinding();
		OnlineDocumentRepository repository = this.onlineDocumentRepository.orElseThrow(this::unavailable);
		Optional<OntOnlineDocument> saved = repository.findBySourceId(binding.id());
		if (saved.map(OntOnlineDocument::revision).orElse(-1L) != request.revision()) {
			LOG.warn("在线文档同步冲突 sourceId={} expectedRevision={}", binding.id(), request.revision());
			throw new BusinessException(409, "DOCUMENT_SYNC_CONFLICT", "文档已被其他任务同步，请刷新后重试");
		}
		OntOnlineDocument document = saved.orElseGet(() -> new OntOnlineDocument(binding.id()));
		boolean changed = document.replace(source.getContentVersion(), content);
		AuthenticatedIdentity operator = scheduled ? null : actor;
		if (saved.isEmpty())
			RecordAuditUtils.created(document, operator);
		writes.saveSnapshot(repository, operator, document, false);
		if (changed)
			sourceVersionService.archiveDocument(operator, source, content);
		String message = changed ? "已更新快照" : "内容未变化";
		return this.onlineDocumentRecordRepository.orElseThrow(this::unavailable)
			.saveAndFlush(new OntOnlineDocumentRecord(actor, binding, scheduled, content, changed, message, elapsedMs))
			.view();
	}

	/**
	 * 只追加同步失败摘要，不改动最后成功内容。
	 * @param actor 来源负责人
	 * @param binding 同步开始时的绑定信息
	 * @param scheduled 是否定时触发
	 * @param status 受控错误状态
	 * @param elapsedMs 耗时毫秒
	 */
	@Transactional
	public void failed(AuthenticatedIdentity actor, ResourceBindingDTO binding, boolean scheduled, int status,
			long elapsedMs) {
		source(actor, binding.id(), false);
		String message = switch (status) {
			case 409 -> "配置已变更或有其他任务完成同步，请刷新";
			case 413 -> "内容大小不符合限制";
			case 415 -> "文档类型或格式不符";
			case 422 -> "请检查远程地址和允许访问的范围";
			case 424 -> "远程授权失败，请核对凭据";
			case 429 -> "访问繁忙，请稍后重试";
			default -> "同步失败，请检查来源和服务状态";
		};
		this.onlineDocumentRecordRepository.orElseThrow(this::unavailable)
			.save(new OntOnlineDocumentRecord(actor, binding, scheduled, null, false, message, elapsedMs));
	}

	/**
	 * 只允许当前配置且启用的在线来源访问正文。
	 * @param actor 来源负责人
	 * @param id 来源标识
	 * @param version 来源配置版本
	 * @param lock 是否在提交时锁定来源
	 * @return 已校验登录归属和页面配置版本的文档来源
	 */
	private OntDataSource activeSource(AuthenticatedIdentity actor, String id, long version, boolean lock) {
		OntDataSource entity = source(actor, id, lock);
		entity.checkVersion(version);
		if (!entity.isEnabled())
			throw new BusinessException(409, "SOURCE_DISABLED", "数据源已停用");
		return entity;
	}

	/**
	 * 按来源负责人定位在线文档。
	 * @param actor 来源负责人
	 * @param id 来源标识
	 * @param lock 是否在提交时锁定来源
	 * @return 已限定归属的在线文档来源
	 */
	private OntDataSource source(AuthenticatedIdentity actor, String id, boolean lock) {
		String key = UuidIdentifier.normalize(id);
		DataSourceRepository repository = this.dataSourceRepository.orElseThrow(this::unavailable);
		OntDataSource entity = (lock ? repository.lockForStructure(key, actor.issuer(), actor.subject())
				: repository.findByIdAndIssuerAndSubject(key, actor.issuer(), actor.subject()))
			.orElseThrow(() -> new BusinessException(404, "SOURCE_MISSING", "数据源不存在"));
		if (!"online-document".equals(entity.connection().connector()))
			throw new BusinessException(400, "INVALID_SOURCE_TYPE", "仅在线文档可使用此操作");
		return entity;
	}

	/**
	 * 统一存储组件缺失时的提示。
	 * @return 数据库存储未装配时的受控错误
	 */
	private BusinessException unavailable() {
		return new BusinessException(503, "DOCUMENT_UNAVAILABLE", "在线文档存储不可用");
	}

}
