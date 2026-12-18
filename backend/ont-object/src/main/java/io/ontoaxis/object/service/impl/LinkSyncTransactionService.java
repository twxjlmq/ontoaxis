package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.LinkStageDTO;
import io.ontoaxis.object.dto.LinkSyncRunDTO;
import io.ontoaxis.object.dto.LinkSyncStartDTO;
import io.ontoaxis.object.repository.impl.JooqLinkMatchingRepository;
import io.ontoaxis.object.repository.impl.JooqLinkSyncRepository;
import io.ontoaxis.object.repository.impl.JooqLinkTypeRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 关联同步短事务，锁顺序为关联定义、运行和按标识排序的两个端点类型。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LinkSyncTransactionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(LinkSyncTransactionService.class);

	private final JooqLinkTypeRepository jooqLinkTypeRepository;

	private final JooqLinkSyncRepository jooqLinkSyncRepository;

	private final JooqLinkMatchingRepository jooqLinkMatchingRepository;

	private final DataReadProperties dataReadProperties;

	private final LinkMappingService linkMappingService;

	/**
	 * 事务外完成远程读取，事务内只操作关联定义、暂存和可见事实。
	 * @param jooqLinkTypeRepository 类型目录及引用锁
	 * @param jooqLinkSyncRepository 运行和暂存仓储
	 * @param jooqLinkMatchingRepository 关系匹配与事实仓储
	 * @param dataReadProperties 服务端读取限额
	 * @param linkMappingService 端点和列映射解析器
	 */
	public LinkSyncTransactionService(JooqLinkTypeRepository jooqLinkTypeRepository,
			JooqLinkSyncRepository jooqLinkSyncRepository, JooqLinkMatchingRepository jooqLinkMatchingRepository,
			DataReadProperties dataReadProperties, LinkMappingService linkMappingService) {
		this.linkMappingService = linkMappingService;
		this.jooqLinkTypeRepository = jooqLinkTypeRepository;
		this.jooqLinkSyncRepository = jooqLinkSyncRepository;
		this.jooqLinkMatchingRepository = jooqLinkMatchingRepository;
		this.dataReadProperties = dataReadProperties;
	}

	/**
	 * 从同一版本领取一次同步，相同请求仅返回原运行状态。
	 * @param actor 可信入口解析的负责人
	 * @param typeId 关联类型标识
	 * @param version 期望版本，创建时为零
	 * @param id 本次同步运行号
	 * @param preview 仅试算差异，不写入事实
	 * @return 新运行或幂等重放结果
	 */
	@Transactional
	public LinkSyncStartDTO begin(AuthenticatedIdentity actor, String typeId, long version, String id,
			boolean preview) {
		var type = jooqLinkTypeRepository.get(actor, typeId, true);
		if (jooqLinkSyncRepository.recover(typeId, dataReadProperties.timeoutSeconds() + 210L) > 0)
			LOG.warn("清理超时关联同步 typeId={}", typeId);
		var known = jooqLinkSyncRepository.find(typeId, id);
		if (known.isPresent()) {
			var prior = known.get();
			if (prior.release() != version || prior.preview() != preview)
				throw new BusinessException(409, "LINK_REQUEST_CHANGED", "同一运行号不能更改预览模式或版本");
			return new LinkSyncStartDTO(prior, null, null);
		}
		if (type.version() != version)
			throw stale();
		String readId = UUID.randomUUID().toString();
		jooqLinkSyncRepository.start(actor, typeId, version, id, preview, readId);
		return new LinkSyncStartDTO(jooqLinkSyncRepository.find(typeId, id).orElseThrow(), type.definition(), readId);
	}

	/**
	 * 每个暂存批次必须仍处于活动运行。
	 * @param actor 可信入口解析的负责人
	 * @param run 已验证归属的同步运行
	 * @param batch 已完成类型转换的暂存行
	 * @param offset 此前累计的行数
	 */
	@Transactional
	public void stage(AuthenticatedIdentity actor, LinkSyncRunDTO run, List<LinkStageDTO> batch, int offset) {
		if (!active(run))
			throw stale();
		jooqLinkSyncRepository.stage(actor, run.id(), batch, offset);
	}

	/**
	 * 在同一快照下验证完整性、端点、唯一性和基数，预览分支不写事实。
	 * @param actor 可信入口解析的负责人
	 * @param start 已领取的运行及固定定义
	 * @param count 数据集返回的总行数，外键模式由数据库确认
	 * @return 发布或预览结论
	 */
	@Transactional
	public LinkSyncRunDTO commit(AuthenticatedIdentity actor, LinkSyncStartDTO start, int count) {
		var run = start.run();
		var type = jooqLinkTypeRepository.get(actor, run.typeId(), true);
		if (type.version() != run.release() || !active(run))
			throw stale();
		var definition = start.definition();
		jooqLinkTypeRepository.lockEndpoints(actor, definition);
		if ("FOREIGN_KEY".equals(definition.mode())) {
			linkMappingService.resolve(actor, definition);
			count = jooqLinkMatchingRepository.stageForeignKeys(actor, run.id(), definition,
					dataReadProperties.maxRows());
		}
		if (count > dataReadProperties.maxRows())
			throw new BusinessException(413, "LINK_LIMIT", "关联匹配超过配置行数上限，已有关系保持不变");
		var issues = jooqLinkMatchingRepository.issues(run, definition);
		if (!issues.isEmpty()) {
			LOG.warn("关联质量检查失败 runId={} issues={}", run.id(), issues.size());
			return jooqLinkSyncRepository.finish(actor, run, 0, 0, 0, issues);
		}
		var counts = jooqLinkMatchingRepository.differences(run, definition, count);
		if (!run.preview())
			jooqLinkMatchingRepository.publish(actor, run, definition, counts);
		return jooqLinkSyncRepository.finish(actor, run, count, counts[0], counts[1], List.of());
	}

	/**
	 * 提交异常后使用新的短事务记录失败，已完成的结果不被覆盖。
	 * @param actor 可信入口解析的负责人
	 * @param run 已验证归属的同步运行
	 * @param issue 安全的失败提示
	 * @return 最终运行状态
	 */
	@Transactional
	public LinkSyncRunDTO fail(AuthenticatedIdentity actor, LinkSyncRunDTO run, String issue) {
		var current = jooqLinkSyncRepository.find(run.typeId(), run.id()).orElseThrow();
		return "RUNNING".equals(current.status())
				? jooqLinkSyncRepository.finish(actor, current, 0, 0, 0, List.of(issue)) : current;
	}

	/**
	 * 暂存和提交前锁定运行行，拒绝过期提交。
	 * @param run 已验证归属的同步运行
	 * @return 仍有写入权时为真
	 */
	private boolean active(LinkSyncRunDTO run) {
		return jooqLinkSyncRepository.find(run.typeId(), run.id())
			.filter(r -> "RUNNING".equals(r.status()))
			.isPresent();
	}

	/**
	 * 构造版本或运行状态冲突。
	 * @return 并发变更异常
	 */
	private BusinessException stale() {
		return new BusinessException(409, "LINK_CHANGED", "关联版本或运行状态已变更，请刷新后重试");
	}

}
