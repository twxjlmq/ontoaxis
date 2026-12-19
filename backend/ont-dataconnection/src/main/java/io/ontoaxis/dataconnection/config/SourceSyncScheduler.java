package io.ontoaxis.dataconnection.config;

import java.util.List;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.SourceSyncRunDTO;
import io.ontoaxis.dataconnection.service.impl.ApiEndpointFetchService;
import io.ontoaxis.dataconnection.service.impl.OnlineDocumentSyncService;
import io.ontoaxis.dataconnection.service.impl.SourceSyncPlanService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 在独立线程调度远程来源，每次按计划所有者的当前身份和权限执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "ontoaxis.tasks.enabled", havingValue = "true")
public class SourceSyncScheduler {

	private static final SafeLogger LOG = SafeLogger.getLogger(SourceSyncScheduler.class);

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final RoleAdmissionLookup roleAdmissionLookup;

	private final AuthorizationDataProvider authorizationDataProvider;

	private final SourceSyncPlanService sourceSyncPlanService;

	private final ApiEndpointFetchService apiEndpointFetchService;

	private final OnlineDocumentSyncService onlineDocumentSyncService;

	/**
	 * 按执行时的身份与权限调用各类同步服务。
	 * @param identityPlatformDirectory 当前身份目录
	 * @param roleAdmissionLookup 账号停用状态查询
	 * @param authorizationDataProvider 当前权限查询
	 * @param sourceSyncPlanService 同步计划存储
	 * @param apiEndpointFetchService 接口检查与执行
	 * @param onlineDocumentSyncService 在线文档同步服务
	 */
	public SourceSyncScheduler(IdentityPlatformDirectory identityPlatformDirectory,
			RoleAdmissionLookup roleAdmissionLookup, AuthorizationDataProvider authorizationDataProvider,
			SourceSyncPlanService sourceSyncPlanService, ApiEndpointFetchService apiEndpointFetchService,
			OnlineDocumentSyncService onlineDocumentSyncService) {
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.roleAdmissionLookup = roleAdmissionLookup;
		this.authorizationDataProvider = authorizationDataProvider;
		this.sourceSyncPlanService = sourceSyncPlanService;
		this.apiEndpointFetchService = apiEndpointFetchService;
		this.onlineDocumentSyncService = onlineDocumentSyncService;
	}

	/**
	 * 隔离出站请求和系统只读任务。
	 * @return 由 Spring 管理的单线程调度器
	 */
	@Bean(defaultCandidate = false)
	static ThreadPoolTaskScheduler sourceSyncTimer() {
		var timer = new ThreadPoolTaskScheduler();
		timer.setThreadNamePrefix("source-sync-");
		return timer;
	}

	/**
	 * 单次领取一项，防止同一周期被多个进程重复触发。
	 */
	@Scheduled(fixedDelay = 2000, scheduler = "sourceSyncTimer")
	public void dispatchDuePlan() {
		sourceSyncPlanService.claim().ifPresent(this::runScheduledSync);
	}

	/**
	 * 区分配置失效和临时故障，临时失败留待下个周期。
	 * @param run 本次已领取的计划版本及身份
	 */
	private void runScheduledSync(SourceSyncRunDTO run) {
		String result = "同步成功";
		boolean pause = false;
		try {
			var owner = owner(run);
			if (!sourceSyncPlanService.isCurrent(run))
				return;
			LOG.debug("开始定时同步 sourceId={} planId={}", run.sourceId(), run.id());
			if (run.endpointId() == null)
				onlineDocumentSyncService.sync(owner, run.sourceId(), run.sourceVersion(), true);
			else
				apiEndpointFetchService.syncScheduled(owner, run.sourceId(), run.sourceVersion(), run.endpointId(),
						run.endpointVersion());
			LOG.info("定时同步完成 sourceId={} planId={}", run.sourceId(), run.id());
		}
		catch (SecurityException ex) {
			result = "权限已失效";
			pause = true;
			LOG.warn("定时同步缺少权限 planId={}", run.id(), ex);
		}
		catch (BusinessException ex) {
			pause = List.of(401, 403, 404).contains(ex.status()) || List
				.of("SOURCE_CHANGED", "SOURCE_DISABLED", "API_DISABLED", "API_CHANGED", "POST_CONFIRM_REQUIRED",
						"INVALID_SOURCE_TYPE")
				.contains(ex.code());
			result = "同步失败 · " + ex.code();
			LOG.warn("定时同步失败 planId={} code={}", run.id(), ex.code(), ex);
		}
		catch (RuntimeException ex) {
			result = "同步异常";
			LOG.error("定时同步异常 planId={}", run.id(), ex);
		}
		sourceSyncPlanService.finish(run, result, pause);
	}

	/**
	 * 重新查询身份目录和授权，账号停用或权限撤销时拒绝执行。
	 * @param run 本次已领取的计划版本及身份
	 * @return 本次执行身份
	 */
	private AuthenticatedIdentity owner(SourceSyncRunDTO run) {
		if (!run.issuer().equals(identityPlatformDirectory.issuer())
				|| roleAdmissionLookup.isSuspended(run.issuer(), run.subject()))
			throw new SecurityException();
		var user = identityPlatformDirectory.getUser(run.subject());
		if (!user.enabled() || !run.subject().equals(user.id()))
			throw new SecurityException();
		var actor = new AuthenticatedIdentity(run.issuer(), user.id(), user.username(), user.displayName());
		if (!authorizationDataProvider.loadAuthorization(actor)
			.permissions()
			.containsAll(List.of("dataconnection:data-source:read", "dataconnection:data-source:execute")))
			throw new SecurityException();
		return actor;
	}

}
