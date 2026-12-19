package io.ontoaxis.aip.service.impl;

import java.util.Set;
import io.ontoaxis.aip.enums.AiLogicBlockKind;
import io.ontoaxis.aip.enums.AiLogicOutputType;

import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.AiLogicDetailDTO;
import io.ontoaxis.aip.dto.AiLogicSummaryDTO;
import io.ontoaxis.aip.repository.impl.JooqAiLogicRepository;
import io.ontoaxis.aip.repository.impl.JooqAgentRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 个人 AI 函数的修订和发布。允许先保存未完成的编排，正式执行只能按发布记录读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AiLogicService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AiLogicService.class);

	private static final Set<String> BLOCKS = java.util.Arrays.stream(AiLogicBlockKind.values())
		.map(Enum::name)
		.collect(java.util.stream.Collectors.toUnmodifiableSet());

	private static final Set<String> OUTPUTS = java.util.Arrays.stream(AiLogicOutputType.values())
		.map(Enum::name)
		.collect(java.util.stream.Collectors.toUnmodifiableSet());

	private final JooqAiLogicRepository jooqAiLogicRepository;

	private final AiLogicExecutor aiLogicExecutor;

	private final JooqAgentRepository jooqAgentRepository;

	/**
	 * @param jooqAgentRepository 发布时占用引用的助手
	 * @param jooqAiLogicRepository 个人函数与历史修订
	 * @param aiLogicExecutor 正式发布前校验编排和依赖
	 */
	public AiLogicService(JooqAiLogicRepository jooqAiLogicRepository, AiLogicExecutor aiLogicExecutor,
			JooqAgentRepository jooqAgentRepository) {
		this.jooqAgentRepository = jooqAgentRepository;
		this.jooqAiLogicRepository = jooqAiLogicRepository;
		this.aiLogicExecutor = aiLogicExecutor;
	}

	/**
	 * @param actor 函数所有人
	 * @param keyword 名称或说明关键字
	 * @param page 页码
	 * @param size 每页数量
	 * @param publishedOnly 仅查询已发布的修订
	 * @return 本人可见的函数目录
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AiLogicSummaryDTO> list(AuthenticatedIdentity actor, String keyword, int page, int size,
			boolean publishedOnly) {
		PageRequest.validateSearch(keyword, page, size);
		if (keyword.indexOf(0) >= 0)
			throw invalid("搜索关键字不能包含空字符");
		LOG.trace("查询 AI 函数目录 page={} size={}", page, size);
		return this.jooqAiLogicRepository.list(actor, keyword.strip(), page, size, publishedOnly);
	}

	/**
	 * @param actor 函数所有人
	 * @param id 函数标识
	 * @param page 页码
	 * @param size 每页数量
	 * @param publishedOnly 仅查询已发布的修订
	 * @return 本人每次保存的修订
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AiLogicSummaryDTO> versions(AuthenticatedIdentity actor, String id, int page, int size,
			boolean publishedOnly) {
		PageRequest.validateSearch("", page, size);
		return this.jooqAiLogicRepository.versions(actor, id, page, size, publishedOnly);
	}

	/**
	 * @param actor 函数所有人
	 * @param id 函数标识
	 * @param version 保存修订号，零读取最新工作稿
	 * @return 编辑器中的定义
	 */
	public AiLogicDetailDTO detail(AuthenticatedIdentity actor, String id, long version) {
		if (version < 0)
			throw invalid("修订号不能为负数");
		return this.jooqAiLogicRepository.detail(actor, id, version, false);
	}

	/**
	 * @param actor 函数所有人
	 * @param id 函数标识
	 * @param release 已发布的修订号，零仅查询最新发布版
	 * @return 含发布事实的固定定义
	 */
	public AiLogicDetailDTO published(AuthenticatedIdentity actor, String id, long release) {
		if (release < 0)
			throw invalid("发布版本不能为负数");
		return this.jooqAiLogicRepository.detail(actor, id, release, true);
	}

	/**
	 * @param actor 函数所有人
	 * @param id 函数标识，新建时为空
	 * @param version 预期修订号，新建时传零
	 * @param definition 输入、步骤和输出定义
	 * @param note 保存说明
	 * @return 新的工作稿
	 */
	@Transactional
	public AiLogicDetailDTO save(AuthenticatedIdentity actor, String id, long version, AiLogicDefinitionDTO definition,
			String note) {
		if ((id == null ? version != 0 : version <= 0) || definition.name().isBlank()
				|| !OUTPUTS.contains(definition.outputType())
				|| definition.blocks().stream().anyMatch(block -> !BLOCKS.contains(block.kind())))
			throw invalid("请核对函数名称、修订号、步骤和返回类型");
		String key = this.jooqAiLogicRepository.save(actor, id, version, definition, note);
		LOG.info("保存 AI 函数 id={} version={} blocks={}", key, version + 1, definition.blocks().size());
		return detail(actor, key, 0);
	}

	/**
	 * @param actor 函数所有人
	 * @param id 函数标识
	 * @param version 待发布的当前修订号
	 * @return 已发布定义
	 */
	@Transactional
	public AiLogicDetailDTO publish(AuthenticatedIdentity actor, String id, long version) {
		var saved = detail(actor, id, 0);
		if (saved.summary().version() != version || saved.summary().published())
			throw new BusinessException(409, "AI_LOGIC_CONFLICT", "函数版本或发布状态已改变，请刷新后重试");
		LOG.debug("校验 AI 函数发布依赖 id={} version={}", id, version);
		saved.definition()
			.blocks()
			.stream()
			.filter(block -> "AGENT".equals(block.kind()))
			.map(block -> block.resourceId())
			.distinct()
			.sorted()
			.forEach(key -> this.jooqAgentRepository.reserve(actor, key, false));
		this.aiLogicExecutor.validate(actor, saved.definition());
		this.jooqAiLogicRepository.publish(actor, id, version);
		LOG.info("发布 AI 函数 id={} version={}", id, version);
		return detail(actor, id, 0);
	}

	/**
	 * @param actor 函数所有人
	 * @param id 函数标识
	 * @param version 预期工作版本
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		this.jooqAiLogicRepository.delete(actor, id, version);
		LOG.info("删除 AI 函数 id={} version={}", id, version);
	}

	private static BusinessException invalid(String message) {
		return new BusinessException(422, "AI_LOGIC_INVALID", message);
	}

}
