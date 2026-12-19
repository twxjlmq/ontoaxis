package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ObjectScheduleDTO;
import io.ontoaxis.object.repository.impl.JooqObjectScheduleRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 由对象类型所有者配置固定版本的周期同步。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectScheduleService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectScheduleService.class);

	private final JooqObjectTypeRepository jooqObjectTypeRepository;

	private final JooqObjectScheduleRepository jooqObjectScheduleRepository;

	/**
	 * 计划遵循对象类型的归属。
	 * @param jooqObjectTypeRepository 类型与映射版本仓储
	 * @param jooqObjectScheduleRepository 定时计划管理
	 */
	public ObjectScheduleService(JooqObjectTypeRepository jooqObjectTypeRepository,
			JooqObjectScheduleRepository jooqObjectScheduleRepository) {
		this.jooqObjectTypeRepository = jooqObjectTypeRepository;
		this.jooqObjectScheduleRepository = jooqObjectScheduleRepository;
	}

	/**
	 * 只有当前负责人可读取计划。
	 * @param actor 授权入口解析的负责人
	 * @param typeId 对象类型标识
	 * @return 当前配置或默认关闭状态
	 */
	public ObjectScheduleDTO getObjectSchedule(AuthenticatedIdentity actor, String typeId) {
		long release = this.jooqObjectTypeRepository.loadTypeSummary(actor, typeId).version();
		return this.jooqObjectScheduleRepository.loadSyncSchedule(typeId, release);
	}

	/**
	 * 零表示停用，其余计划必须绑定数据集。
	 * @param actor 授权入口解析的负责人
	 * @param typeId 对象类型标识
	 * @param release 固定的对象类型版本
	 * @param version 计划并发版本，首次设置为零
	 * @param minutes 间隔分钟数，零表示停用
	 * @return 保存后的计划版本
	 */
	@Transactional
	public ObjectScheduleDTO save(AuthenticatedIdentity actor, String typeId, long release, long version, int minutes) {
		var type = jooqObjectTypeRepository.loadTypeSummary(actor, typeId);
		if (minutes != 0 && (minutes < 15 || minutes > 10080
				|| jooqObjectTypeRepository.definition(type, 0).datasetId().isBlank())) {
			LOG.warn("对象同步计划配置无效 typeId={} interval={}", typeId, minutes);
			throw new BusinessException(422, "INVALID_SCHEDULE", "请选择已绑定数据集的类型，执行间隔须为 15 至 10080 分钟");
		}
		jooqObjectScheduleRepository.save(actor, typeId, release, version, minutes);
		LOG.info("设置对象同步计划 typeId={} release={} minutes={}", typeId, release, minutes);
		return jooqObjectScheduleRepository.loadSyncSchedule(typeId, release);
	}

}
