package io.ontoaxis.dataconnection.service.impl;

import java.util.Optional;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.ApiEndpointDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointReadDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointResultDTO;
import io.ontoaxis.dataconnection.dto.SaveApiEndpointDTO;
import io.ontoaxis.dataconnection.entity.OntApiEndpoint;
import io.ontoaxis.dataconnection.entity.OntDataSource;
import io.ontoaxis.dataconnection.repository.ApiEndpointRepository;
import io.ontoaxis.dataconnection.repository.DataSourceRepository;
import io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * REST 接口配置与快照的短事务边界。出站前后校验来源归属、状态和版本，远程调用由 ApiEndpointFetchService 完成。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ApiEndpointService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ApiEndpointService.class);

	private final JpaSourceWriteRepository writes;

	private final Optional<DataSourceRepository> dataSourceRepository;

	private final Optional<ApiEndpointRepository> apiEndpointRepository;

	private final SourceVersionService sourceVersionService;

	private final SourceActivityService sourceActivityService;

	/**
	 * 注入可选存储与记录服务。
	 * @param sourceVersionService 内容版本归档
	 * @param dataSourceRepository 来源仓储
	 * @param apiEndpointRepository 接口仓储
	 * @param sourceActivityService 活动记录服务
	 * @param writes 接入资源写入仓储
	 */
	public ApiEndpointService(Optional<DataSourceRepository> dataSourceRepository,
			Optional<ApiEndpointRepository> apiEndpointRepository, SourceActivityService sourceActivityService,
			SourceVersionService sourceVersionService, JpaSourceWriteRepository writes) {
		this.writes = writes;
		this.sourceVersionService = sourceVersionService;
		this.dataSourceRepository = dataSourceRepository;
		this.apiEndpointRepository = apiEndpointRepository;
		this.sourceActivityService = sourceActivityService;
	}

	/**
	 * 未配置存储时的错误。
	 * @return 未配置存储时的错误
	 */
	private BusinessException unavailable() {
		return new BusinessException(503, "API_STORAGE_UNAVAILABLE", "接口存储不可用");
	}

	/**
	 * 版本不匹配时的错误。
	 * @return 版本不匹配时的错误
	 */
	private BusinessException conflict() {
		return new BusinessException(409, "API_CHANGED", "接口已改变，请刷新后重试");
	}

	/**
	 * 本地接口仓储。
	 * @return 本地接口仓储
	 */
	private ApiEndpointRepository endpoints() {
		return apiEndpointRepository.orElseThrow(this::unavailable);
	}

	/**
	 * 本人负责的 REST 来源。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param write 是否在写入时锁定来源
	 * @return 本人负责的 REST 来源
	 */
	private OntDataSource source(AuthenticatedIdentity actor, String sourceId, boolean write) {
		var repo = dataSourceRepository.orElseThrow(this::unavailable);
		String id = UuidIdentifier.normalize(sourceId);
		var source = (write ? repo.lockForStructure(id, actor.issuer(), actor.subject())
				: repo.findByIdAndIssuerAndSubject(id, actor.issuer(), actor.subject()))
			.orElseThrow(() -> new BusinessException(404, "SOURCE_MISSING", "数据源不存在"));
		if (!"rest-api".equals(source.connection().connector()))
			throw new BusinessException(400, "INVALID_SOURCE_TYPE", "仅支持 REST API 来源");
		return source;
	}

	/**
	 * 本来源内符合版本的接口。
	 * @param source 已核验归属的来源
	 * @param id 接口标识
	 * @param version 接口配置版本
	 * @return 本来源内符合版本的接口
	 */
	private OntApiEndpoint requireEndpoint(OntDataSource source, String id, Long version) {
		var endpoint = endpoints().findBySourceIdAndId(source.getId(), UuidIdentifier.normalize(id))
			.orElseThrow(() -> new BusinessException(404, "API_MISSING", "接口不存在"));
		if (version != null && endpoint.view().version() != version)
			throw conflict();
		return endpoint;
	}

	/**
	 * 不加载提取结果的分页列表。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param query 名称或路径关键词
	 * @param page 页码，从一开始
	 * @param size 每页条数
	 * @return 不加载提取结果的分页列表
	 */
	@Transactional(readOnly = true)
	public AccessPage<ApiEndpointDTO> list(AuthenticatedIdentity actor, String sourceId, String query, int page,
			int size) {
		var source = source(actor, sourceId, false);
		var result = endpoints().search(source.getId(), source.getContentVersion(), query.strip(),
				PageRequest.of(page - 1, size));
		return new AccessPage<>(result.getContent(), result.getTotalElements());
	}

	/**
	 * 新建或按预期版本替换的接口定义。配置写入不触发网络请求。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param endpointId 接口标识
	 * @param command 接口定义
	 * @return 新建或按预期版本替换的接口定义
	 */
	@Transactional
	public ApiEndpointDTO save(AuthenticatedIdentity actor, String sourceId, String endpointId,
			SaveApiEndpointDTO command) {
		var source = source(actor, sourceId, true);
		source.checkVersion(command.sourceVersion());
		if ((endpointId == null) != (command.version() == null))
			throw new BusinessException(400, "API_VERSION_REQUIRED", "修改接口须提交预期版本");
		ApiEndpointRules.validate(command);
		var endpoint = endpointId == null ? new OntApiEndpoint(source.getId())
				: requireEndpoint(source, endpointId, command.version());
		if (endpoints().existsBySourceIdAndNameAndIdNot(source.getId(), command.name().strip(), endpoint.getId()))
			throw new BusinessException(409, "API_NAME_DUPLICATE", "同一数据源内接口名称不可重复");
		endpoint.apply(actor, command);
		var saved = writes.save(endpoints(), actor, endpoint, endpointId == null);
		record(actor, source, saved, endpointId == null ? "新增接口" : "修改接口");
		return saved.view();
	}

	/**
	 * 启停后的接口状态。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @param endpointId 接口标识
	 * @param endpointVersion 接口配置版本
	 * @return 启停后的接口状态
	 */
	@Transactional
	public ApiEndpointDTO toggle(AuthenticatedIdentity actor, String sourceId, long sourceVersion, String endpointId,
			long endpointVersion) {
		var source = source(actor, sourceId, true);
		source.checkVersion(sourceVersion);
		var endpoint = requireEndpoint(source, endpointId, endpointVersion);
		endpoint.toggle(actor);
		var saved = writes.save(endpoints(), actor, endpoint, false);
		record(actor, source, saved, saved.view().enabled() ? "启用接口" : "停用接口");
		return saved.view();
	}

	/**
	 * 移除接口配置及其本地结果，不请求外部系统。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @param endpointId 接口标识
	 * @param endpointVersion 接口配置版本
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String sourceId, long sourceVersion, String endpointId,
			long endpointVersion) {
		var source = source(actor, sourceId, true);
		source.checkVersion(sourceVersion);
		var endpoint = requireEndpoint(source, endpointId, endpointVersion);
		writes.delete(endpoints(), actor, endpoint);
		record(actor, source, endpoint, "删除接口");
	}

	/**
	 * 当前可读取的快照，停用接口仍可查看。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param endpointId 接口标识
	 * @return 当前可读取的快照，停用接口仍可查看
	 */
	@Transactional(readOnly = true)
	public ApiEndpointResultDTO snapshot(AuthenticatedIdentity actor, String sourceId, String endpointId) {
		var source = source(actor, sourceId, false);
		return requireEndpoint(source, endpointId, null).snapshot(source.getContentVersion());
	}

	/**
	 * 经过启停、路径及版本核验的请求上下文。
	 * @param source 已核验归属的来源
	 * @param endpoint 当前接口
	 * @param getOnly 是否仅接受 GET
	 * @param confirmPost 是否明确确认 POST 副作用
	 * @return 经过启停、路径及版本核验的请求上下文
	 */
	private ApiEndpointReadDTO prepare(OntDataSource source, OntApiEndpoint endpoint, boolean getOnly,
			boolean confirmPost) {
		if (!source.isEnabled() || !endpoint.view().enabled())
			throw new BusinessException(409, "API_DISABLED", "来源或接口已停用");
		if ("POST".equals(endpoint.view().method()) && (getOnly || !confirmPost))
			throw new BusinessException(400, "POST_CONFIRM_REQUIRED", "仅可手动确认后执行 POST 请求");
		return new ApiEndpointReadDTO(source.resourceBinding(), endpoint.view(), endpoint.revision());
	}

	/**
	 * 核验当前来源下的接口及配置版本，允许停用的接口关闭已有计划。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @param endpointId 接口标识
	 * @param endpointVersion 接口配置版本
	 * @param enabling 是否正在启用定时同步
	 */
	@Transactional(readOnly = true)
	public void checkPlanTarget(AuthenticatedIdentity actor, String sourceId, long sourceVersion, String endpointId,
			long endpointVersion, boolean enabling) {
		var source = source(actor, sourceId, false);
		source.checkVersion(sourceVersion);
		var endpoint = requireEndpoint(source, endpointId, endpointVersion);
		if (enabling)
			prepare(source, endpoint, true, false);
	}

	/**
	 * 手动执行或调度前的来源和接口。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @param endpointId 接口标识
	 * @param endpointVersion 接口配置版本
	 * @param getOnly 是否仅接受 GET
	 * @param confirmPost 是否明确确认 POST 副作用
	 * @return 手动执行或调度前的来源和接口
	 */
	@Transactional(readOnly = true)
	public ApiEndpointReadDTO begin(AuthenticatedIdentity actor, String sourceId, long sourceVersion, String endpointId,
			long endpointVersion, boolean getOnly, boolean confirmPost) {
		var source = source(actor, sourceId, false);
		source.checkVersion(sourceVersion);
		return prepare(source, requireEndpoint(source, endpointId, endpointVersion), getOnly, confirmPost);
	}

	/**
	 * 可用于手动检查的首个 GET，缺少时不向外部发起 POST。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @return 可用于手动检查的首个 GET，缺少时不向外部发起 POST
	 */
	@Transactional(readOnly = true)
	public Optional<ApiEndpointReadDTO> firstGet(AuthenticatedIdentity actor, String sourceId, long sourceVersion) {
		var source = source(actor, sourceId, false);
		source.checkVersion(sourceVersion);
		return endpoints().findFirstBySourceIdAndEnabledTrueAndMethodOrderByName(source.getId(), "GET")
			.map(endpoint -> prepare(source, endpoint, true, false));
	}

	/**
	 * 调用完成后仍有效的接口。锁定来源阻止校验与写入之间发生换绑。
	 * @param source 已按操作要求读取或锁定的来源
	 * @param read 执行前核实的接口和来源
	 * @return 调用完成后仍有效的接口
	 */
	private OntApiEndpoint recheck(OntDataSource source, ApiEndpointReadDTO read) {
		source.checkVersion(read.source().version());
		var endpoint = requireEndpoint(source, read.endpoint().id(), read.endpoint().version());
		if (endpoint.revision() != read.revision())
			throw new BusinessException(409, "API_SYNC_CONFLICT", "另一任务已同步该接口，请刷新后重试");
		return endpoint;
	}

	/**
	 * 检查或预览结束时复核版本。
	 * @param actor 已认证负责人
	 * @param read 执行前核实的接口和来源
	 */
	@Transactional(readOnly = true)
	public void verify(AuthenticatedIdentity actor, ApiEndpointReadDTO read) {
		recheck(source(actor, read.source().id(), false), read);
	}

	/**
	 * 成功落库的提取结果。新请求不能把过期内容写回新版本。
	 * @param actor 已认证负责人
	 * @param read 执行前核实的接口和来源
	 * @param result 已通过映射校验的提取结果
	 * @param scheduled 定时任务只使用负责人授权，不能代替其署名
	 * @return 成功落库的提取结果
	 */
	@Transactional
	public ApiEndpointResultDTO complete(AuthenticatedIdentity actor, ApiEndpointReadDTO read,
			ApiEndpointResultDTO result, boolean scheduled) {
		var source = source(actor, read.source().id(), true);
		var endpoint = recheck(source, read);
		endpoint.replace(source.getContentVersion(), result);
		AuthenticatedIdentity operator = scheduled ? null : actor;
		writes.saveSnapshot(endpoints(), operator, endpoint, false);
		sourceVersionService.archiveApi(operator, source, endpoint, result);
		record(operator, source, endpoint, scheduled ? "定时同步接口" : "同步接口");
		return endpoint.snapshot(source.getContentVersion());
	}

	/**
	 * 仅记录操作名和接口身份，排除地址、参数与结果内容。
	 * @param actor 当前调用者
	 * @param source 已核验归属的来源
	 * @param endpoint 当前接口
	 * @param action 操作名称
	 */
	private void record(AuthenticatedIdentity actor, OntDataSource source, OntApiEndpoint endpoint, String action) {
		sourceActivityService.change(actor, source.view("rest-api", source.connection().address()), action,
				endpoint.view().name());
		LOG.info("接口变更待提交 sourceId={} endpointId={} action={} version={}", source.getId(), endpoint.getId(), action,
				endpoint.view().version());
	}

}
