package io.ontoaxis.dataconnection.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.ApiEndpointResultDTO;
import io.ontoaxis.dataconnection.dto.OnlineDocumentContentDTO;
import io.ontoaxis.dataconnection.dto.RemoteDocumentDTO;
import io.ontoaxis.dataconnection.dto.SourceVersionDTO;
import io.ontoaxis.dataconnection.dto.SourceVersionScopeDTO;
import io.ontoaxis.dataconnection.entity.OntApiEndpoint;
import io.ontoaxis.dataconnection.entity.OntDataSource;
import io.ontoaxis.dataconnection.entity.OntOnlineDocument;
import io.ontoaxis.dataconnection.entity.OntOnlineDocumentRecord;
import io.ontoaxis.dataconnection.entity.OntSourceVersion;
import io.ontoaxis.dataconnection.repository.ApiEndpointRepository;
import io.ontoaxis.dataconnection.repository.DataSourceRepository;
import io.ontoaxis.dataconnection.repository.OnlineDocumentRecordRepository;
import io.ontoaxis.dataconnection.repository.OnlineDocumentRepository;
import io.ontoaxis.dataconnection.repository.SourceVersionRepository;
import io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 远程来源的本地版本管理。 同步时先刷新当前快照取得行锁，再归档新内容。恢复时使用相同的乐观锁与写入顺序，
 * 只读取已保存的版本，不重放远端请求。旧配置的内容不参与当前配置的查询或恢复。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SourceVersionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(SourceVersionService.class);

	private static final int RETAINED = 20;

	private final Optional<SourceVersionRepository> sourceVersionRepository;

	private final Optional<DataSourceRepository> dataSourceRepository;

	private final Optional<ApiEndpointRepository> apiEndpointRepository;

	private final Optional<OnlineDocumentRepository> onlineDocumentRepository;

	private final Optional<OnlineDocumentRecordRepository> onlineDocumentRecordRepository;

	private final SourceActivityService sourceActivityService;

	private final JpaSourceWriteRepository writes;

	/**
	 * 按系统存储开关装配版本与快照仓储。
	 * @param sourceVersionRepository 内容版本
	 * @param dataSourceRepository 来源归属
	 * @param apiEndpointRepository 接口配置与快照
	 * @param onlineDocumentRepository 文档快照
	 * @param onlineDocumentRecordRepository 文档同步记录
	 * @param writes 接入资源写入仓储
	 * @param sourceActivityService 来源变更记录
	 */
	public SourceVersionService(Optional<SourceVersionRepository> sourceVersionRepository,
			Optional<DataSourceRepository> dataSourceRepository, Optional<ApiEndpointRepository> apiEndpointRepository,
			Optional<OnlineDocumentRepository> onlineDocumentRepository,
			Optional<OnlineDocumentRecordRepository> onlineDocumentRecordRepository,
			SourceActivityService sourceActivityService, JpaSourceWriteRepository writes) {
		this.writes = writes;
		this.sourceVersionRepository = sourceVersionRepository;
		this.dataSourceRepository = dataSourceRepository;
		this.apiEndpointRepository = apiEndpointRepository;
		this.onlineDocumentRepository = onlineDocumentRepository;
		this.onlineDocumentRecordRepository = onlineDocumentRecordRepository;
		this.sourceActivityService = sourceActivityService;
	}

	/**
	 * @return 未启用数据库时的受控错误
	 */
	private BusinessException unavailable() {
		return new BusinessException(503, "VERSION_UNAVAILABLE", "内容版本存储不可用");
	}

	/**
	 * @return 当前版本仓储
	 */
	private SourceVersionRepository versions() {
		return sourceVersionRepository.orElseThrow(this::unavailable);
	}

	/**
	 * 在文档快照写入的同一事务内归档。
	 * @param actor 来源负责人
	 * @param source 当前有效来源，归档按内容绑定版本分组
	 * @param content 文档内容
	 */
	void archiveDocument(AuthenticatedIdentity actor, OntDataSource source, OnlineDocumentContentDTO content) {
		append(actor, scope(source, null), content, 0, 0);
	}

	/**
	 * 在接口快照写入的同一事务内归档，只保留提取结果。
	 * @param actor 来源负责人
	 * @param source 当前来源
	 * @param endpoint 已写入快照的接口
	 * @param result 已验证的完整结果
	 */
	void archiveApi(AuthenticatedIdentity actor, OntDataSource source, OntApiEndpoint endpoint,
			ApiEndpointResultDTO result) {
		var content = OnlineDocumentContentDTO.fromRemote(
				new RemoteDocumentDTO("application/json", result.recordsJson().getBytes(StandardCharsets.UTF_8)));
		append(actor, scope(source, endpoint), content, result.recordCount(), 0);
	}

	/**
	 * 当前快照的乐观锁已刷新，按每个来源条目分配连续序号并删除超期版本。
	 * @param actor 来源负责人
	 * @param scope 当前配置范围
	 * @param content 内容及摘要
	 * @param count 记录数
	 * @param restoredFrom 恢复自哪个版本，直接同步为零
	 * @return 新增的版本或相邻重复的版本
	 */
	private SourceVersionDTO append(AuthenticatedIdentity actor, SourceVersionScopeDTO scope,
			OnlineDocumentContentDTO content, int count, long restoredFrom) {
		var current = currentVersion(scope);
		if (current != null && current.sha256().equals(content.sha256())
				&& current.contentType().equals(content.contentType())) {
			LOG.debug("跳过相同内容 sourceId={} endpointId={} number={}", scope.sourceId(), scope.endpointId(),
					current.number());
			return current;
		}
		var repository = versions();
		long next = repository.lastNumber(scope.sourceId(), scope.endpointId()) + 1;
		var added = repository.saveAndFlush(new OntSourceVersion(actor, scope, next, content, count, restoredFrom));
		int removed = next > RETAINED ? repository.prune(scope.sourceId(), scope.endpointId(), next - RETAINED) : 0;
		LOG.info("来源内容版本待提交 sourceId={} endpointId={} number={} restoredFrom={} removed={}", scope.sourceId(),
				scope.endpointId(), next, restoredFrom, removed);
		return added.summary();
	}

	/**
	 * @param scope 当前配置范围
	 * @return 当前内容版本，首次同步前为空
	 */
	private SourceVersionDTO currentVersion(SourceVersionScopeDTO scope) {
		return versions()
			.summaries(scope.sourceId(), scope.sourceVersion(), scope.endpointId(), scope.generation(),
					PageRequest.of(0, 1))
			.getContent()
			.stream()
			.findFirst()
			.orElse(null);
	}

	/**
	 * 统一校验所有者和配置，恢复期间阻止换绑。
	 * @param actor 当前登录人
	 * @param sourceId 来源标识
	 * @param sourceVersion 预期来源版本
	 * @param restore 是否恢复快照
	 * @return 已核实的来源
	 */
	private OntDataSource source(AuthenticatedIdentity actor, String sourceId, long sourceVersion, boolean restore) {
		var repository = dataSourceRepository.orElseThrow(this::unavailable);
		String id = UuidIdentifier.normalize(sourceId);
		var source = (restore ? repository.lockForStructure(id, actor.issuer(), actor.subject())
				: repository.findByIdAndIssuerAndSubject(id, actor.issuer(), actor.subject()))
			.orElseThrow(() -> new BusinessException(404, "SOURCE_MISSING", "数据源不存在"));
		source.checkVersion(sourceVersion);
		if (!source.isEnabled())
			throw new BusinessException(409, "SOURCE_DISABLED", "数据源已停用");
		return source;
	}

	/**
	 * @param source 已核验的来源
	 * @param endpointId 接口标识，文档为空
	 * @param endpointVersion 接口配置版本，文档为零
	 * @return 本来源对应的有效接口，在线文档为空
	 */
	private OntApiEndpoint endpoint(OntDataSource source, String endpointId, long endpointVersion) {
		String type = source.connection().connector();
		if ("online-document".equals(type) && endpointId == null && endpointVersion == 0)
			return null;
		if (!"rest-api".equals(type) || endpointId == null)
			throw new BusinessException(400, "INVALID_VERSION_TARGET", "请检查来源类型和接口标识");
		var endpoint = apiEndpointRepository.orElseThrow(this::unavailable)
			.findBySourceIdAndId(source.getId(), UuidIdentifier.normalize(endpointId))
			.orElseThrow(() -> new BusinessException(404, "API_MISSING", "接口不存在"));
		if (endpoint.view().version() != endpointVersion)
			throw new BusinessException(409, "API_CHANGED", "接口配置已变化，请刷新");
		return endpoint;
	}

	/**
	 * @param source 本人来源
	 * @param endpoint 已核验的接口，文档为空
	 * @return 服务端可信的内容范围
	 */
	private SourceVersionScopeDTO scope(OntDataSource source, OntApiEndpoint endpoint) {
		return new SourceVersionScopeDTO(source.getId(), source.getContentVersion(),
				endpoint == null ? null : endpoint.getId(), endpoint == null ? 0 : endpoint.historyGeneration());
	}

	/**
	 * @param actor 当前登录人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @param endpointId 接口标识，文档为空
	 * @param endpointVersion 接口版本，文档为零
	 * @param page 页码，从一开始
	 * @param size 每页数量
	 * @return 当前配置的版本摘要，不加载历史正文
	 */
	@Transactional(readOnly = true)
	public AccessPage<SourceVersionDTO> list(AuthenticatedIdentity actor, String sourceId, long sourceVersion,
			String endpointId, long endpointVersion, int page, int size) {
		var source = source(actor, sourceId, sourceVersion, false);
		var scope = scope(source, endpoint(source, endpointId, endpointVersion));
		var summaries = versions().summaries(scope.sourceId(), scope.sourceVersion(), scope.endpointId(),
				scope.generation(), PageRequest.of(page - 1, size));
		LOG.trace("查询来源版本 sourceId={} endpointId={} page={} total={}", scope.sourceId(), scope.endpointId(), page,
				summaries.getTotalElements());
		return new AccessPage<>(summaries.getContent(), summaries.getTotalElements());
	}

	/**
	 * @param actor 当前登录人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @param endpointId 接口标识，文档为空
	 * @param endpointVersion 接口版本，文档为零
	 * @param versionId 历史内容标识
	 * @return 已限定归属及配置的内容
	 */
	@Transactional(readOnly = true)
	public OnlineDocumentContentDTO detail(AuthenticatedIdentity actor, String sourceId, long sourceVersion,
			String endpointId, long endpointVersion, String versionId) {
		var source = source(actor, sourceId, sourceVersion, false);
		var scope = scope(source, endpoint(source, endpointId, endpointVersion));
		return findVersion(scope, versionId).content();
	}

	/**
	 * @param scope 已核实的来源范围
	 * @param versionId 历史内容标识
	 * @return 该范围内指定的历史版本
	 */
	private OntSourceVersion findVersion(SourceVersionScopeDTO scope, String versionId) {
		return versions()
			.findBySourceIdAndSourceVersionAndEndpointIdAndGenerationAndId(scope.sourceId(), scope.sourceVersion(),
					scope.endpointId(), scope.generation(), UuidIdentifier.normalize(versionId))
			.orElseThrow(() -> new BusinessException(404, "VERSION_MISSING", "未找到指定版本，请刷新"));
	}

	/**
	 * 恢复为新版本。先取得当前快照及其行版本，再核对用户查看时的内容版本，防止并发覆盖。
	 * @param actor 当前登录人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @param endpointId 接口标识，文档为空
	 * @param endpointVersion 接口版本，文档为零
	 * @param versionId 要恢复的版本
	 * @param currentId 操作前看到的当前版本
	 * @return 恢复后的版本摘要
	 */
	@Transactional
	public SourceVersionDTO restore(AuthenticatedIdentity actor, String sourceId, long sourceVersion, String endpointId,
			long endpointVersion, String versionId, String currentId) {
		var source = source(actor, sourceId, sourceVersion, true);
		var endpoint = endpoint(source, endpointId, endpointVersion);
		if (endpoint != null && !endpoint.view().enabled())
			throw new BusinessException(409, "API_DISABLED", "接口已停用");
		var scope = scope(source, endpoint);
		OntOnlineDocument document = endpoint != null ? null
				: onlineDocumentRepository.orElseThrow(this::unavailable)
					.findBySourceIdAndSourceVersion(source.getId(), source.getContentVersion())
					.orElseThrow(() -> new BusinessException(404, "DOCUMENT_NOT_SYNCED", "没有当前文档快照"));
		var selected = findVersion(scope, versionId);
		var current = currentVersion(scope);
		if (current == null || !current.id().equals(UuidIdentifier.normalize(currentId))) {
			var conflict = new BusinessException(409, "VERSION_CHANGED", "当前内容已变化，请刷新版本列表");
			LOG.warn("恢复时当前版本已变化 sourceId={} endpointId={} versionId={}", source.getId(), scope.endpointId(),
					selected.getId(), conflict);
			throw conflict;
		}
		var metadata = selected.summary();
		if (current.sha256().equals(metadata.sha256()) && current.contentType().equals(metadata.contentType()))
			throw new BusinessException(409, "VERSION_UNCHANGED", "所选内容与当前版本相同");
		var content = selected.content();
		var restored = new OnlineDocumentContentDTO(content.contentType(), content.bytes(), content.sha256(),
				Instant.now(), null);
		if (document != null) {
			document.replace(source.getContentVersion(), restored);
			writes.saveSnapshot(onlineDocumentRepository.orElseThrow(this::unavailable), actor, document, true);
			onlineDocumentRecordRepository.orElseThrow(this::unavailable)
				.save(new OntOnlineDocumentRecord(actor, source.resourceBinding(), false, restored, true,
						"恢复版本 V" + metadata.number(), 0));
		}
		else {
			endpoint.replace(source.getContentVersion(),
					new ApiEndpointResultDTO("", new String(restored.bytes(), StandardCharsets.UTF_8),
							metadata.recordCount(), restored.fetchedAt()));
			writes.saveSnapshot(apiEndpointRepository.orElseThrow(this::unavailable), actor, endpoint, true);
		}
		var result = append(actor, scope, restored, metadata.recordCount(), metadata.number());
		sourceActivityService.change(actor, source.view(source.connection().connector(), source.connection().address()),
				"恢复内容版本", (endpoint == null ? "在线文档" : endpoint.view().name()) + " · V" + metadata.number() + " → V"
						+ result.number());
		return result;
	}

}
