package io.ontoaxis.dataconnection.service.impl;

import java.time.Instant;
import java.util.Optional;

import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.SourceSyncPlanDTO;
import io.ontoaxis.dataconnection.dto.SourceSyncRunDTO;
import io.ontoaxis.dataconnection.entity.OntSourceSyncPlan;
import io.ontoaxis.dataconnection.repository.SourceSyncPlanRepository;
import io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 保存定时同步设置，在远程执行前后分开提交领取与结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SourceSyncPlanService {

	private final JpaSourceWriteRepository writes;

	private final Optional<SourceSyncPlanRepository> sourceSyncPlanRepository;

	private final DataSourceService dataSourceService;

	private final ApiEndpointService apiEndpointService;

	private final SourceActivityService sourceActivityService;

	private final boolean available;

	/**
	 * 绑定来源、接口及可选的计划存储。
	 * @param sourceSyncPlanRepository 同步计划存储
	 * @param dataSourceService 来源归属和版本查询
	 * @param apiEndpointService 接口检查与执行
	 * @param sourceActivityService 来源变更记录
	 * @param available 服务端调度开关
	 * @param writes 接入资源写入仓储
	 */
	public SourceSyncPlanService(Optional<SourceSyncPlanRepository> sourceSyncPlanRepository,
			DataSourceService dataSourceService, ApiEndpointService apiEndpointService,
			SourceActivityService sourceActivityService, @Value("${ontoaxis.tasks.enabled:false}") boolean available,
			JpaSourceWriteRepository writes) {
		this.writes = writes;
		this.sourceSyncPlanRepository = sourceSyncPlanRepository;
		this.dataSourceService = dataSourceService;
		this.apiEndpointService = apiEndpointService;
		this.sourceActivityService = sourceActivityService;
		this.available = available;
	}

	/**
	 * 存储缺失时拒绝管理请求。
	 * @return 可用的同步计划仓储
	 */
	private SourceSyncPlanRepository repository() {
		return sourceSyncPlanRepository.orElseThrow(() -> new BusinessException(503, "PLANS_UNAVAILABLE", "同步计划存储不可用"));
	}

	/**
	 * 限定计划粒度，禁止对整个 API 基础地址调度。
	 * @param connector 来源类型
	 * @param endpointId 接口标识，在线文档为空
	 * @return 规范化的接口标识，在线文档为空
	 */
	private String target(String connector, String endpointId) {
		if ("rest-api".equals(connector) && endpointId != null)
			return UuidIdentifier.normalize(endpointId);
		if ("online-document".equals(connector) && endpointId == null)
			return null;
		throw new BusinessException(400, "INVALID_PLAN_TYPE", "只支持在线文档或指定的 GET 接口");
	}

	/**
	 * 只向本人返回当前来源的执行状态。
	 * @param actor 已认证的来源负责人
	 * @param id 来源标识
	 * @param endpointId 接口标识，在线文档为空
	 * @param endpointVersion 接口配置版本，在线文档为零
	 * @return 计划当前状态，无计划时返回默认设置
	 */
	@Transactional(readOnly = true)
	public SourceSyncPlanDTO getSourceSyncPlan(AuthenticatedIdentity actor, String id, String endpointId,
			long endpointVersion) {
		var source = dataSourceService.detail(actor, id);
		var endpoint = target(source.connector(), endpointId);
		if (endpoint != null)
			apiEndpointService.checkPlanTarget(actor, source.id(), source.version(), endpoint, endpointVersion, false);
		return repository().findBySourceIdAndEndpointId(source.id(), endpoint)
			.map(plan -> plan.summary(available, source.version(), endpointVersion))
			.orElseGet(() -> new SourceSyncPlanDTO(available, false, 60, "", "", "未设置", 0, null));
	}

	/**
	 * 输入版本变化时要求重新确认，防止原计划自动切换到新目标。
	 * @param actor 已认证的来源负责人
	 * @param id 来源标识
	 * @param endpointId 接口标识，在线文档为空
	 * @param sourceVersion 来源配置版本
	 * @param endpointVersion 接口配置版本，在线文档为零
	 * @param version 计划版本
	 * @param minutes 同步间隔，5 至 43200 分钟
	 * @param enabled 是否启用定时同步
	 * @return 提交后的计划摘要
	 */
	@Transactional
	public SourceSyncPlanDTO configure(AuthenticatedIdentity actor, String id, String endpointId, long sourceVersion,
			long endpointVersion, long version, int minutes, boolean enabled) {
		var source = dataSourceService.detail(actor, id);
		var endpoint = target(source.connector(), endpointId);
		if (source.version() != sourceVersion || enabled && !source.enabled())
			throw new BusinessException(409, "SOURCE_CHANGED", "来源已变更或停用");
		if (minutes < 5 || minutes > 43200 || endpoint == null && endpointVersion != 0)
			throw new BusinessException(400, "INVALID_INTERVAL", "请核对定时同步设置");
		if (enabled && !available)
			throw new BusinessException(409, "SCHEDULE_DISABLED", "服务端未启用任务调度");
		if (endpoint != null)
			apiEndpointService.checkPlanTarget(actor, source.id(), sourceVersion, endpoint, endpointVersion, enabled);
		var existing = repository().findBySourceIdAndEndpointId(source.id(), endpoint);
		if (existing.map(OntSourceSyncPlan::revision).orElse(0L) != version)
			throw new BusinessException(409, "PLAN_CHANGED", "计划已变更，请刷新");
		if (!enabled && existing.isEmpty())
			return new SourceSyncPlanDTO(available, false, 60, "", "", "未设置", 0, null);
		var plan = existing.orElseGet(() -> new OntSourceSyncPlan(actor, source.id(), endpoint));
		plan.configure(sourceVersion, endpointVersion, minutes, enabled);
		if (existing.isEmpty())
			RecordAuditUtils.created(plan, actor);
		else
			RecordAuditUtils.updated(plan, actor);
		var saved = writes.save(repository(), actor, plan, existing.isEmpty());
		sourceActivityService.change(actor, source, enabled ? "启用定时同步" : "关闭定时同步",
				(endpoint == null ? "在线文档" : "GET 接口") + (enabled ? " · 每 " + minutes + " 分钟" : ""));
		return saved.summary(available, sourceVersion, endpointVersion);
	}

	/**
	 * 每次只处理一项，下一次触发时间在请求之前提交。
	 * @return 已推进执行时间的计划，无到期任务时为空
	 */
	@Transactional
	public Optional<SourceSyncRunDTO> claim() {
		if (!available || sourceSyncPlanRepository.isEmpty())
			return Optional.empty();
		var now = Instant.now();
		return repository().due(now).map(plan -> {
			plan.advance(now);
			OntSourceSyncPlan saved = repository().saveAndFlush(plan);
			return saved.toSyncRun();
		});
	}

	/**
	 * 目录查询可能较慢，完成后重新核对计划状态。
	 * @param run 已领取的计划
	 * @return 计划仍有效且未被用户修改时为真
	 */
	@Transactional(readOnly = true)
	public boolean isCurrent(SourceSyncRunDTO run) {
		return repository().existsByIdAndVersionAndEnabledTrue(run.id(), run.version());
	}

	/**
	 * 输入或权限失效时停止后续周期，等待重新启用。
	 * @param run 本次已领取的计划版本及身份
	 * @param result 不含正文和凭据的状态摘要
	 * @param pause 是否停止后续周期
	 */
	@Transactional
	public void finish(SourceSyncRunDTO run, String result, boolean pause) {
		repository().findForUpdateById(run.id()).ifPresent(plan -> plan.finish(run.version(), result, pause));
	}

}
