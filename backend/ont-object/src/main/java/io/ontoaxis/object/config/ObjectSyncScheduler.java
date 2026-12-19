package io.ontoaxis.object.config;

import java.util.Set;
import java.util.UUID;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.DueObjectScheduleDTO;
import io.ontoaxis.object.repository.impl.JooqObjectScheduleRepository;
import io.ontoaxis.object.service.ObjectSyncAuthorization;
import io.ontoaxis.object.service.impl.ObjectSyncService;
import io.ontoaxis.object.service.impl.ObjectSyncTransactionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 独立调度对象同步，领取后使用当前身份与权限重新执行固定版本映射。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "ontoaxis.tasks.enabled", havingValue = "true")
public class ObjectSyncScheduler {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectSyncScheduler.class);

	private final JooqObjectScheduleRepository jooqObjectScheduleRepository;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final ObjectSyncAuthorization objectSyncAuthorization;

	private final ObjectSyncService objectSyncService;

	private final ObjectSyncTransactionService objectSyncTransactionService;

	/**
	 * 调度器不保留访问令牌或用户的历史授权快照。
	 * @param jooqObjectScheduleRepository 定时计划管理
	 * @param identityPlatformDirectory 可信身份目录
	 * @param objectSyncAuthorization 当前授权复核
	 * @param objectSyncService 对象全量同步服务
	 * @param objectSyncTransactionService 领取、发布与恢复的短事务服务
	 */
	public ObjectSyncScheduler(JooqObjectScheduleRepository jooqObjectScheduleRepository,
			IdentityPlatformDirectory identityPlatformDirectory, ObjectSyncAuthorization objectSyncAuthorization,
			ObjectSyncService objectSyncService, ObjectSyncTransactionService objectSyncTransactionService) {
		this.jooqObjectScheduleRepository = jooqObjectScheduleRepository;
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.objectSyncAuthorization = objectSyncAuthorization;
		this.objectSyncService = objectSyncService;
		this.objectSyncTransactionService = objectSyncTransactionService;
	}

	/**
	 * 避免长查询阻塞其它系统任务。
	 * @return 对象同步专用的单线程调度器
	 */
	@Bean(defaultCandidate = false)
	static ThreadPoolTaskScheduler objectSyncTimer() {
		var timer = new ThreadPoolTaskScheduler();
		timer.setThreadNamePrefix("object-sync-");
		return timer;
	}

	/**
	 * 每次只领取一个计划，失败不立即重复读取来源。
	 */
	@Scheduled(fixedDelay = 5000, scheduler = "objectSyncTimer")
	public void dispatchDuePlan() {
		jooqObjectScheduleRepository.claim().ifPresent(this::runScheduledSync);
	}

	/**
	 * 清理服务中断遗留的暂存批次。
	 */
	@Scheduled(fixedDelay = 60000, scheduler = "objectSyncTimer")
	public void recover() {
		objectSyncTransactionService.recoverInterrupted();
	}

	/**
	 * 复核身份和计划版本后执行同步，过期计划不得覆盖新配置。
	 * @param plan 已领取的计划版本及负责人
	 */
	private void runScheduledSync(DueObjectScheduleDTO plan) {
		boolean pause = false;
		String result;
		try {
			var actor = owner(plan);
			objectSyncAuthorization.requireExecution(actor);
			if (jooqObjectScheduleRepository.loadSyncSchedule(plan.typeId(), plan.release()).version() != plan
				.version())
				return;
			var run = objectSyncService.syncObjects(actor, plan.typeId(), plan.release(), UUID.randomUUID().toString(),
					false, "");
			result = switch (run.status()) {
				case "SUCCEEDED" -> "同步成功";
				case "CANCELLED" -> "已取消";
				default -> "同步失败，请查看同步记录";
			};
			LOG.info("对象定时同步结束 typeId={} runId={} status={}", plan.typeId(), run.id(), run.status());
		}
		catch (BusinessException ex) {
			pause = Set.of(401, 403, 404).contains(ex.status()) || ex.code().equals("STALE_OBJECT_TYPE");
			result = "同步失败 · " + ex.code();
			LOG.warn("对象定时同步被拒绝 typeId={} code={}", plan.typeId(), ex.code(), ex);
		}
		catch (RuntimeException ex) {
			result = "同步异常";
			LOG.error("对象定时同步异常 typeId={}", plan.typeId(), ex);
		}
		jooqObjectScheduleRepository.finish(plan, result, pause);
	}

	/**
	 * 重新读取当前身份源中的账号，拒绝身份域变更与停用账号。
	 * @param plan 已领取的计划版本及负责人
	 * @return 当前有效的执行身份
	 */
	private AuthenticatedIdentity owner(DueObjectScheduleDTO plan) {
		if (!plan.issuer().equals(identityPlatformDirectory.issuer()))
			throw new BusinessException(403, "ISSUER_CHANGED", "同步计划身份源已变更");
		var user = identityPlatformDirectory.getUser(plan.subject());
		if (!user.enabled() || !user.id().equals(plan.subject()))
			throw new BusinessException(403, "OWNER_DISABLED", "同步计划负责人不可用");
		return new AuthenticatedIdentity(plan.issuer(), user.id(), user.username(), user.displayName());
	}

}
