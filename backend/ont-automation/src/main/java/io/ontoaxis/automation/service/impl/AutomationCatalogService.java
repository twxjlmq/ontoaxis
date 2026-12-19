package io.ontoaxis.automation.service.impl;

import java.util.UUID;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationDetailDTO;
import io.ontoaxis.automation.dto.AutomationSummaryDTO;
import io.ontoaxis.automation.enums.AutomationStatus;
import io.ontoaxis.automation.service.AutomationDraftService;
import io.ontoaxis.automation.repository.impl.JooqAutomationCatalogRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 自动化工作定义与发布用例。只有发布才切换事件订阅和执行快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AutomationCatalogService implements AutomationDraftService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AutomationCatalogService.class);

	private final JooqAutomationCatalogRepository jooqAutomationCatalogRepository;

	private final AutomationTriggerService automationTriggerService;

	private final AutomationQueueService automationQueueService;

	/**
	 * @param jooqAutomationCatalogRepository 规则与发布快照
	 * @param automationTriggerService 发布校验和订阅起点
	 * @param automationQueueService 切换版本前的未消费事件
	 */
	public AutomationCatalogService(JooqAutomationCatalogRepository jooqAutomationCatalogRepository,
			AutomationTriggerService automationTriggerService, AutomationQueueService automationQueueService) {
		this.automationQueueService = automationQueueService;
		this.jooqAutomationCatalogRepository = jooqAutomationCatalogRepository;
		this.automationTriggerService = automationTriggerService;
	}

	/**
	 * @param actor 负责人
	 * @param query 关键字
	 * @param status 规则状态，空值不限
	 * @param page 页码
	 * @param size 每页数量
	 * @return 当前用户的自动化规则
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AutomationSummaryDTO> list(AuthenticatedIdentity actor, String query, AutomationStatus status,
			int page, int size) {
		PageRequest.validateSearch(query, page, size);
		if (query.indexOf(0) >= 0) {
			throw new BusinessException(400, "AUTOMATION_INVALID", "搜索关键字不能包含空字符");
		}
		LOG.trace("查询自动化目录 status={} page={} size={}", status, page, size);
		return this.jooqAutomationCatalogRepository.findRules(actor, query.strip(), status, page, size);
	}

	/**
	 * @param actor 负责人
	 * @param id 规则标识
	 * @return 规则工作摘要
	 */
	public AutomationSummaryDTO summary(AuthenticatedIdentity actor, String id) {
		return this.jooqAutomationCatalogRepository.getSummary(actor, id);
	}

	/**
	 * @param actor 负责人
	 * @param id 规则标识
	 * @param release 发布序号，零为工作定义
	 * @return 规则详情
	 */
	@Override
	public AutomationDetailDTO detail(AuthenticatedIdentity actor, String id, long release) {
		if (release < 0) {
			throw new BusinessException(422, "AUTOMATION_VERSION", "发布序号不能为负数");
		}
		return this.jooqAutomationCatalogRepository.getDetail(actor, id, release);
	}

	/**
	 * @param actor 负责人
	 * @param id 规则标识
	 * @param version 预期工作版本
	 * @return 与指定版本一致的工作定义
	 */
	public AutomationDetailDTO current(AuthenticatedIdentity actor, String id, long version) {
		AutomationDetailDTO draft = detail(actor, id, 0);
		checkVersion(draft.summary(), version);
		return draft;
	}

	/**
	 * @param actor 负责人
	 * @param id 规则标识，创建时为空
	 * @param version 预期工作版本，创建时为零
	 * @param definition 工作定义，保存时允许未配置完触发器和效果
	 * @return 保存后的规则
	 */
	@Override
	@Transactional
	public AutomationDetailDTO save(AuthenticatedIdentity actor, String id, long version,
			AutomationDefinitionDTO definition) {
		if (id == null ? version != 0 : version <= 0) {
			throw new BusinessException(422, "AUTOMATION_VERSION", "创建时版本为零，修改时请指定工作版本");
		}
		if (id != null) {
			AutomationDetailDTO draft = current(actor, id, version);
			if (draft.definition().equals(definition)) {
				LOG.debug("自动化工作定义未变更 ruleId={} version={}", id, version);
				return draft;
			}
		}
		String key = id == null ? UUID.randomUUID().toString() : id;
		this.jooqAutomationCatalogRepository.save(actor, key, version, definition);
		LOG.info("保存自动化工作定义 ruleId={} version={}", key, version + 1);
		return detail(actor, key, 0);
	}

	/**
	 * 校验触发条件和效果，并在同一事务中切换版本与初始游标。
	 * @param actor 负责人及执行人
	 * @param id 规则标识
	 * @param version 预期工作版本
	 * @return 启用后的工作定义
	 */
	@Transactional
	public AutomationDetailDTO publish(AuthenticatedIdentity actor, String id, long version) {
		AutomationDetailDTO draft = this.jooqAutomationCatalogRepository.getDraft(actor, id, true);
		checkVersion(draft.summary(), version);
		if (draft.summary().enabled() && !draft.summary().changed()) {
			throw new BusinessException(409, "AUTOMATION_UNCHANGED", "当前规则已启用且没有可发布的变更");
		}
		LOG.debug("核验自动化发布条件 ruleId={} version={}", id, version);
		long cursor = this.automationTriggerService.activate(actor, draft.definition());
		if (draft.summary().enabled()) {
			var previous = detail(actor, id, draft.summary().release()).definition();
			boolean same = previous.triggerType().equals(draft.definition().triggerType())
					&& previous.sourceId().equalsIgnoreCase(draft.definition().sourceId())
					&& (!"DATASET".equals(previous.triggerType())
							|| previous.eventKind().equals(draft.definition().eventKind()));
			this.automationQueueService.beforeSwitch(actor, id, draft.summary().release(), previous,
					same ? cursor : this.automationTriggerService.head(actor, previous));
		}
		this.jooqAutomationCatalogRepository.publish(actor, id, version, cursor);
		this.automationQueueService.baseline(actor, id, draft.summary().release() + 1, draft.definition());
		AutomationDetailDTO updated = detail(actor, id, 0);
		LOG.info("发布自动化规则 ruleId={} release={} cursor={}", id, updated.summary().release(), cursor);
		return updated;
	}

	/**
	 * @param actor 负责人
	 * @param id 规则标识
	 * @param version 预期工作版本
	 * @return 停止接收新事件后的工作定义
	 */
	@Transactional
	public AutomationDetailDTO disable(AuthenticatedIdentity actor, String id, long version) {
		AutomationSummaryDTO rule = summary(actor, id);
		checkVersion(rule, version);
		if (!rule.enabled()) {
			throw new BusinessException(409, "AUTOMATION_INACTIVE", "规则未启用");
		}
		this.jooqAutomationCatalogRepository.disable(actor, id, version);
		LOG.info("停用自动化规则 ruleId={} release={}", id, rule.release());
		return detail(actor, id, 0);
	}

	/**
	 * @param actor 负责人
	 * @param id 规则标识
	 * @param version 预期工作版本
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		AutomationSummaryDTO rule = summary(actor, id);
		checkVersion(rule, version);
		if (rule.release() > 0) {
			throw new BusinessException(409, "AUTOMATION_PUBLISHED", "已发布的规则不能删除，请停用规则");
		}
		this.jooqAutomationCatalogRepository.delete(actor, id, version);
		LOG.info("删除自动化草稿 ruleId={} version={}", id, version);
	}

	/**
	 * @param rule 已读取的规则摘要
	 * @param version 调用方预期的工作版本
	 */
	private void checkVersion(AutomationSummaryDTO rule, long version) {
		if (rule.version() != version) {
			LOG.warn("自动化规则版本冲突 ruleId={} expected={} actual={}", rule.id(), version, rule.version());
			throw new BusinessException(409, "AUTOMATION_CONFLICT", "规则版本已变更，请刷新后重试");
		}
	}

}
