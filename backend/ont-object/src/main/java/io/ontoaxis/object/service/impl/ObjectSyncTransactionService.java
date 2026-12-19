package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ObjectSyncRunDTO;
import io.ontoaxis.object.dto.ObjectSyncStartDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.repository.impl.JooqObjectSyncRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link ObjectSyncService} 的短事务边界。先锁类型再锁运行，远程查询不持有这些锁。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectSyncTransactionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectSyncTransactionService.class);

	private final JooqObjectTypeRepository jooqObjectTypeRepository;

	private final JooqObjectSyncRepository jooqObjectSyncRepository;

	/**
	 * 使用同一业务库的类型与同步仓储。
	 * @param jooqObjectTypeRepository 类型及发布版本仓储
	 * @param jooqObjectSyncRepository 运行与暂存仓储
	 */
	public ObjectSyncTransactionService(JooqObjectTypeRepository jooqObjectTypeRepository,
			JooqObjectSyncRepository jooqObjectSyncRepository) {
		this.jooqObjectTypeRepository = jooqObjectTypeRepository;
		this.jooqObjectSyncRepository = jooqObjectSyncRepository;
	}

	/**
	 * 在类型锁下区分幂等重放与全新读取，只有同版本失败或取消任务可作为重试来源。
	 * @param actor 已授权的类型负责人
	 * @param typeId 对象类型标识
	 * @param release 当前映射发布版本
	 * @param id 同步运行标识
	 * @param preview 是否仅计算差异
	 * @param retryOf 同版本原运行号，首次为空串
	 * @return 领取结果，重放时不提供读取定义
	 * @throws BusinessException 发布版本、重试来源或请求参数冲突
	 */
	@Transactional
	public ObjectSyncStartDTO begin(AuthenticatedIdentity actor, String typeId, long release, String id,
			boolean preview, String retryOf) {
		return claim(actor, typeId, release, id, preview, retryOf, "");
	}

	/**
	 * 在领取时锁定上一次成功提交的适用边界，不接受客户端指定游标值。
	 * @param actor 已授权的类型负责人
	 * @param typeId 对象类型标识
	 * @param release 映射发布版本
	 * @param id 运行请求号
	 * @param preview 是否仅计算差异
	 * @param retryOf 失败或取消的原运行号
	 * @param cursorField 需与原请求和重试来源一致的增量列
	 * @return 领取结果，含本轮读取下界
	 */
	@Transactional
	public ObjectSyncStartDTO begin(AuthenticatedIdentity actor, String typeId, long release, String id,
			boolean preview, String retryOf, String cursorField) {
		return claim(actor, typeId, release, id, preview, retryOf, cursorField);
	}

	private ObjectSyncStartDTO claim(AuthenticatedIdentity actor, String typeId, long release, String id,
			boolean preview, String retryOf, String cursorField) {
		if (cursorField.length() > 255 || cursorField.indexOf(0) >= 0
				|| !cursorField.isEmpty() && cursorField.isBlank())
			throw new BusinessException(422, "SYNC_CURSOR_INVALID", "请指定有效的增量同步列");
		this.jooqObjectTypeRepository.lockStatus(actor, typeId);
		if (this.jooqObjectSyncRepository.recoverInterrupted(typeId) > 0)
			LOG.warn("已恢复本类型中断的对象同步 typeId={}", typeId);
		Optional<ObjectSyncRunDTO> existing = this.jooqObjectSyncRepository.find(typeId, id);
		if (existing.isPresent()) {
			ObjectSyncRunDTO run = existing.get();
			if (run.release() != release || run.preview() != preview || !run.retryOf().equals(retryOf)
					|| !run.cursorField().equals(cursorField))
				throw new BusinessException(409, "SYNC_MISMATCH", "同一请求号不能改变同步参数");
			return new ObjectSyncStartDTO(run, null, "");
		}
		ObjectTypeSummaryDTO type = this.jooqObjectTypeRepository.loadTypeSummary(actor, typeId);
		if (type.version() != release)
			throw stale();
		ObjectTypeDefinitionDTO definition = this.jooqObjectTypeRepository.definition(type, release);
		if (definition.datasetId().isBlank())
			throw new BusinessException(422, "SYNC_UNBOUND", "请先绑定数据集并保存对象类型");
		if (!retryOf.isEmpty()) {
			this.jooqObjectSyncRepository.find(typeId, retryOf)
				.filter(r -> r.release() == release && r.preview() == preview && r.cursorField().equals(cursorField)
						&& ("FAILED".equals(r.status()) || "CANCELLED".equals(r.status())))
				.orElseThrow(() -> new BusinessException(409, "SYNC_RETRY_INVALID", "仅可重试版本和同步范围一致的失败或取消运行"));
		}
		String lowerBound = cursorField.isEmpty() ? ""
				: this.jooqObjectSyncRepository.lowerBound(typeId, release, definition, cursorField);
		this.jooqObjectSyncRepository.start(actor, typeId, release, definition, id, preview, retryOf, cursorField);
		return new ObjectSyncStartDTO(this.jooqObjectSyncRepository.lock(typeId, id), definition, lowerBound);
	}

	/**
	 * 与取消和失败清理串行，禁止延迟返回的查询重新生成已清除的暂存行。
	 * @param actor 已授权的类型负责人
	 * @param run 已领取的运行
	 * @param key 业务键属性编码
	 * @param batch 当前批次的规范化对象属性
	 * @param offset 前序已暂存行数
	 * @throws BusinessException 任务已结束或遇到重复业务键
	 */
	@Transactional
	public void stage(AuthenticatedIdentity actor, ObjectSyncRunDTO run, String key, List<Map<String, String>> batch,
			int offset) {
		if (!"RUNNING".equals(this.jooqObjectSyncRepository.lock(run.typeId(), run.id()).status()))
			throw new BusinessException(409, "SYNC_ENDED", "同步已结束");
		this.jooqObjectSyncRepository.stage(actor, run.id(), key, batch, offset);
	}

	/**
	 * 在授权复核后锁定版本和任务状态，随后提交变更、事件和成功结果。
	 * @param actor 已授权的类型负责人
	 * @param run 已领取的运行
	 * @param definition 固定版本的映射定义
	 * @param count 经完整性检查的源行数
	 * @return 事务提交的结果或已结束的运行
	 * @throws BusinessException 类型变化或暂存行与读取结果不一致
	 */
	@Transactional
	public ObjectSyncRunDTO commit(AuthenticatedIdentity actor, ObjectSyncRunDTO run,
			ObjectTypeDefinitionDTO definition, int count) {
		return complete(actor, run, definition, count, "");
	}

	/**
	 * @param actor 已授权的类型负责人
	 * @param run 已领取的运行
	 * @param definition 固定版本的映射定义
	 * @param count 完整读取行数
	 * @param cursorValue 服务端根据本轮全部行计算的候选进度
	 * @return 与对象及事件一起提交的运行摘要
	 */
	@Transactional
	public ObjectSyncRunDTO commit(AuthenticatedIdentity actor, ObjectSyncRunDTO run,
			ObjectTypeDefinitionDTO definition, int count, String cursorValue) {
		return complete(actor, run, definition, count, cursorValue);
	}

	private ObjectSyncRunDTO complete(AuthenticatedIdentity actor, ObjectSyncRunDTO run,
			ObjectTypeDefinitionDTO definition, int count, String cursorValue) {
		this.jooqObjectTypeRepository.lockStatus(actor, run.typeId());
		ObjectSyncRunDTO current = this.jooqObjectSyncRepository.lock(run.typeId(), run.id());
		if (!"RUNNING".equals(current.status()))
			return current;
		if (this.jooqObjectTypeRepository.loadTypeSummary(actor, current.typeId()).version() != current.release())
			throw stale();
		if (!current.cursorField().isEmpty() && count > 0 && cursorValue.isEmpty())
			throw new BusinessException(422, "SYNC_CURSOR_INVALID", "增量同步未取得有效进度");
		this.jooqObjectSyncRepository.publish(actor, current, definition, count);
		return this.jooqObjectSyncRepository.finish(actor, run.typeId(), run.id(), "SUCCEEDED", List.of(),
				current.preview() ? "" : cursorValue);
	}

	/**
	 * 失败补偿与主动取消统一检查归属。若提交已成功，保留原运行的最终状态。
	 * @param actor 已授权的类型负责人
	 * @param typeId 对象类型标识
	 * @param id 同步运行标识
	 * @param cancel 主动取消时为真，否则记为失败
	 * @param issues 有界安全提示，不含原始行
	 * @return 最终状态，已成功的运行不会被覆盖
	 */
	@Transactional
	public ObjectSyncRunDTO stop(AuthenticatedIdentity actor, String typeId, String id, boolean cancel,
			List<String> issues) {
		this.jooqObjectTypeRepository.loadTypeSummary(actor, typeId);
		ObjectSyncRunDTO current = this.jooqObjectSyncRepository.lock(typeId, id);
		if (!"RUNNING".equals(current.status()))
			return current;
		return this.jooqObjectSyncRepository.finish(actor, typeId, id, cancel ? "CANCELLED" : "FAILED", issues, "");
	}

	/**
	 * 由轮询任务调用，清理超过读取超时宽限期的遗留运行。
	 */
	@Transactional
	public void recoverInterrupted() {
		int recovered = this.jooqObjectSyncRepository.recoverInterrupted(null);
		if (recovered > 0)
			LOG.warn("已清理超时未完成的对象同步 count={}", recovered);
	}

	/**
	 * 统一启动与提交时的版本冲突提示。
	 * @return 要求刷新类型的业务异常
	 */
	private BusinessException stale() {
		return new BusinessException(409, "STALE_OBJECT_TYPE", "对象类型已变更，请刷新后重新同步");
	}

}
