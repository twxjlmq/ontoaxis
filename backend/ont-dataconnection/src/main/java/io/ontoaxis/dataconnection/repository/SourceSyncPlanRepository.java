package io.ontoaxis.dataconnection.repository;

import java.time.Instant;
import java.util.Optional;
import io.ontoaxis.dataconnection.entity.OntSourceSyncPlan;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 限定来源查询计划，并串行推进同一到期计划的下一次执行时间。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SourceSyncPlanRepository extends Repository<OntSourceSyncPlan, String> {

	/**
	 * 按来源和接口精确查询，空接口匹配在线文档。
	 * @param sourceId 来源标识
	 * @param endpointId 接口标识，在线文档为空
	 * @return 已登记的计划，未设置为空
	 */
	Optional<OntSourceSyncPlan> findBySourceIdAndEndpointId(String sourceId, String endpointId);

	/**
	 * 写锁领取到期最早的单个计划。
	 * @param now 当前领取时间
	 * @return 已锁定计划，未到期为空
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from OntSourceSyncPlan p where p.enabled=true and p.nextRun<=:now order by p.nextRun,p.id limit 1")
	Optional<OntSourceSyncPlan> due(Instant now);

	/**
	 * 写锁复核计划，避免覆盖并发修改。
	 * @param id 计划标识
	 * @return 待更新计划，已删除为空
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<OntSourceSyncPlan> findForUpdateById(String id);

	/**
	 * 立即刷新以获取最新行版本。
	 * @param plan 待提交的计划
	 * @return 版本已更新的计划
	 */
	OntSourceSyncPlan saveAndFlush(OntSourceSyncPlan plan);

	/**
	 * 在远程访问前复核计划是否已被关闭或替换。
	 * @param id 计划标识
	 * @param version 领取后的内部版本
	 * @return 当前计划仍可执行时为真
	 */
	boolean existsByIdAndVersionAndEnabledTrue(String id, long version);

}
