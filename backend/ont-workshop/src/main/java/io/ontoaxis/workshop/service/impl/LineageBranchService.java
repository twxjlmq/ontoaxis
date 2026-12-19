package io.ontoaxis.workshop.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.TreeMap;
import java.util.Objects;
import java.util.stream.Collectors;
import io.ontoaxis.automation.service.AutomationDraftService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.LineageVisibility;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.workshop.dto.LineageBranchCandidateDTO;
import io.ontoaxis.workshop.dto.LineageBranchChangeDTO;
import io.ontoaxis.workshop.dto.LineageBranchDTO;
import io.ontoaxis.workshop.repository.impl.JooqLineageBranchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 只在本人资源范围维护工作流分支。合并在同一事务内重验并按固定顺序更新各工作稿，不触发发布或执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LineageBranchService {

	private static final SafeLogger LOG = SafeLogger.getLogger(LineageBranchService.class);

	private final JooqLineageBranchRepository jooqLineageBranchRepository;

	private final AutomationDraftService automationDraftService;

	private final WorkshopAppService workshopAppService;

	private final LogicCatalogReader logicCatalogReader;

	private final LineageVisibility lineageVisibility;

	/**
	 * @param jooqLineageBranchRepository 分支存储
	 * @param automationDraftService 自动化工作稿
	 * @param workshopAppService 应用工作稿
	 * @param logicCatalogReader 函数签名与发布版本
	 * @param lineageVisibility 当前血缘资源范围
	 */
	public LineageBranchService(JooqLineageBranchRepository jooqLineageBranchRepository,
			AutomationDraftService automationDraftService, WorkshopAppService workshopAppService,
			LogicCatalogReader logicCatalogReader, LineageVisibility lineageVisibility) {
		this.jooqLineageBranchRepository = jooqLineageBranchRepository;
		this.automationDraftService = automationDraftService;
		this.workshopAppService = workshopAppService;
		this.logicCatalogReader = logicCatalogReader;
		this.lineageVisibility = lineageVisibility;
	}

	/**
	 * @param grant 当前访问授权
	 * @param page 页码
	 * @return 全部引用仍可见的本人分支
	 */
	@Transactional(readOnly = true)
	public List<LineageBranchDTO> list(EffectiveAuthorizationDTO grant, int page) {
		PageRequest.validateSearch("", page, 20);
		requireRead(grant);
		return jooqLineageBranchRepository.list(grant.identity(), lineageVisibility.keys(grant), page);
	}

	/**
	 * @param grant 当前访问授权
	 * @param kind 资源类型
	 * @param resourceId 工作稿标识
	 * @return 该工作稿引用的可升级发布版本与兼容性
	 */
	@Transactional(readOnly = true)
	public List<LineageBranchCandidateDTO> candidates(EffectiveAuthorizationDTO grant, String kind, String resourceId) {
		requireRead(grant);
		requireUpdate(grant, kind);
		String id = UuidIdentifier.normalize(resourceId);
		var actor = grant.identity();
		var refs = new LinkedHashSet<Reference>();
		var reader = new BranchFunctionReferences((function, version) -> {
			if (version > 0 && !function.isBlank())
				refs.add(new Reference(function, version));
			return version;
		});
		long base;
		if ("WORKSHOP".equals(kind)) {
			var app = workshopAppService.detail(actor, id, 0);
			base = app.summary().version();
			reader.workshop(app.definition());
		}
		else {
			var rule = automationDraftService.detail(actor, id, 0);
			base = rule.summary().version();
			reader.automation(rule.definition());
		}
		var result = new ArrayList<LineageBranchCandidateDTO>();
		var latest = new HashMap<String, Long>();
		var visible = lineageVisibility.keys(grant);
		for (var ref : refs) {
			if (!visible.contains("FUNCTION:" + ref.id()))
				continue;
			long target = latest.computeIfAbsent(ref.id(), key -> logicCatalogReader.summary(actor, key).release());
			if (target <= ref.version())
				continue;
			String issue = compatibility(actor, ref, target);
			result.add(new LineageBranchCandidateDTO(kind, id, base, ref.id(), ref.version(), target, issue.isEmpty(),
					issue.isEmpty() ? "输入参数与返回类型兼容" : issue));
		}
		LOG.debug("工作稿函数升级候选 kind={} resourceId={} candidates={}", kind, id, result.size());
		return List.copyOf(result);
	}

	/**
	 * @param grant 当前访问授权
	 * @param id 分支标识，新建时为空
	 * @param version 预期分支版本
	 * @param name 分支名称
	 * @param changes 版本升级清单
	 * @return 保存后的草稿
	 */
	@Transactional
	public LineageBranchDTO save(EffectiveAuthorizationDTO grant, String id, long version, String name,
			List<LineageBranchChangeDTO> changes) {
		requireRead(grant);
		if (id.isEmpty() != (version == 0) || version < 0 || name.isBlank() || name.length() > 50
				|| name.codePoints().anyMatch(Character::isISOControl) || changes.isEmpty() || changes.size() > 50)
			throw invalid();
		UUID key = id.isEmpty() ? UUID.randomUUID() : UuidIdentifier.parse(id);
		if (version > 0) {
			var current = jooqLineageBranchRepository.lock(grant.identity(), key, version);
			if (!"DRAFT".equals(current.status()))
				throw state();
			current.changes().forEach(item -> requireUpdate(grant, item.kind()));
		}
		verify(grant, changes, false);
		LOG.info("保存工作流分支 branchId={} version={} changes={}", key, version + 1, changes.size());
		return jooqLineageBranchRepository.save(grant.identity(), key, version, name.strip(), "DRAFT", changes,
				version == 0 ? "CREATE" : "UPDATE");
	}

	/**
	 * @param grant 当前访问授权
	 * @param id 分支标识
	 * @param version 预期分支版本
	 * @param operation 提交、撤回、放弃或合并
	 * @return 操作后的分支状态
	 */
	@Transactional
	public LineageBranchDTO transition(EffectiveAuthorizationDTO grant, String id, long version, String operation) {
		requireRead(grant);
		UUID key = UuidIdentifier.parse(id);
		var branch = jooqLineageBranchRepository.lock(grant.identity(), key, version);
		boolean draft = "DRAFT".equals(branch.status());
		boolean proposed = "PROPOSED".equals(branch.status());
		String status = switch (operation) {
			case "PROPOSE" -> draft ? "PROPOSED" : null;
			case "WITHDRAW" -> proposed ? "DRAFT" : null;
			case "DISCARD" -> draft || proposed ? "DISCARDED" : null;
			case "MERGE" -> proposed ? "MERGED" : null;
			default -> throw invalid();
		};
		if (status == null)
			throw state();
		if ("PROPOSE".equals(operation) || "MERGE".equals(operation))
			verify(grant, branch.changes(), "MERGE".equals(operation));
		else
			checkScope(grant, branch.changes());
		var saved = jooqLineageBranchRepository.save(grant.identity(), key, version, branch.name(), status,
				branch.changes(), operation);
		LOG.info("工作流分支状态已变更 branchId={} operation={} version={}", key, operation, saved.version());
		return saved;
	}

	private void requireRead(EffectiveAuthorizationDTO grant) {
		if (!grant.permissions().containsAll(Set.of("lineage:graph:read", "logic:function:read")))
			throw denied();
	}

	private void requireUpdate(EffectiveAuthorizationDTO grant, String kind) {
		String prefix = switch (kind) {
			case "WORKSHOP" -> "workshop:app:";
			case "AUTOMATION" -> "automation:rule:";
			default -> throw invalid();
		};
		if (!grant.permissions().containsAll(Set.of(prefix + "read", prefix + "update")))
			throw denied();
	}

	private void checkScope(EffectiveAuthorizationDTO grant, List<LineageBranchChangeDTO> changes) {
		var keys = lineageVisibility.keys(grant);
		for (var change : changes) {
			requireUpdate(grant, change.kind());
			if (!keys.contains(change.kind() + ":" + change.resourceId())
					|| !keys.contains("FUNCTION:" + change.functionId()))
				throw denied();
		}
	}

	/** 按资源稳定排序，每一份工作稿只写一次。任何后续变更失败均由外层事务回滚。 */
	private void verify(EffectiveAuthorizationDTO grant, List<LineageBranchChangeDTO> changes, boolean merge) {
		checkScope(grant, changes);
		var actor = grant.identity();
		var groups = changes.stream()
			.collect(Collectors.groupingBy(change -> change.kind() + ":" + change.resourceId(), TreeMap::new,
					Collectors.toList()));
		for (var group : groups.values()) {
			var first = group.getFirst();
			var targets = new HashMap<Reference, Long>();
			for (var change : group) {
				var ref = new Reference(change.functionId(), change.fromVersion());
				if (change.baseVersion() != first.baseVersion() || change.fromVersion() < 1
						|| change.toVersion() <= change.fromVersion() || targets.put(ref, change.toVersion()) != null)
					throw invalid();
				if (logicCatalogReader.summary(actor, ref.id()).release() != change.toVersion())
					throw changed();
				String issue = compatibility(actor, ref, change.toVersion());
				if (!issue.isEmpty())
					throw new BusinessException(409, "BRANCH_SIGNATURE", issue);
			}
			applyBranchChange(actor, first, targets, merge);
		}
	}

	private void applyBranchChange(AuthenticatedIdentity actor, LineageBranchChangeDTO first,
			Map<Reference, Long> targets, boolean merge) {
		var matched = new LinkedHashSet<Reference>();
		var replacements = new BranchFunctionReferences((id, version) -> {
			var ref = new Reference(id, version);
			if (targets.containsKey(ref))
				matched.add(ref);
			return targets.getOrDefault(ref, version);
		});
		String id = first.resourceId();
		if ("WORKSHOP".equals(first.kind())) {
			var draft = workshopAppService.detail(actor, id, 0);
			var updated = replacements.workshop(draft.definition());
			if (first.baseVersion() != draft.summary().version() || matched.size() != targets.size())
				throw changed();
			if (merge)
				workshopAppService.update(actor, id, first.baseVersion(), updated);
		}
		else {
			var draft = automationDraftService.detail(actor, id, 0);
			var updated = replacements.automation(draft.definition());
			if (first.baseVersion() != draft.summary().version() || matched.size() != targets.size())
				throw changed();
			if (merge)
				automationDraftService.save(actor, id, first.baseVersion(), updated);
		}
	}

	/** 绑定按名称匹配，忽略参数顺序和说明，集合类型标识也必须相同。 */
	private String compatibility(AuthenticatedIdentity actor, Reference ref, long target) {
		var original = logicCatalogReader.detail(actor, ref.id(), ref.version()).definition();
		var next = logicCatalogReader.detail(actor, ref.id(), target).definition();
		if (!original.outputType().equals(next.outputType()))
			return "返回类型已改变，请在设计器中重新绑定";
		if (!signature(original).equals(signature(next)))
			return "输入名称、类型或对象集合类型已改变，请在设计器中重新绑定";
		return "";
	}

	private Map<String, LogicInputDTO> signature(LogicDefinitionDTO definition) {
		return definition.inputs()
			.stream()
			.collect(Collectors.toMap(LogicInputDTO::name,
					input -> new LogicInputDTO(input.name(), input.type(), "", Objects.toString(input.typeId(), ""))));
	}

	private BusinessException denied() {
		LOG.warn("工作流分支引用不可见或缺少修改权限");
		return new BusinessException(403, "BRANCH_DENIED", "请检查资源可见范围及函数读取和工作稿修改权限");
	}

	private BusinessException changed() {
		LOG.warn("工作流分支基线或引用版本不一致");
		return new BusinessException(409, "BRANCH_BASE_CHANGED", "工作稿或函数版本已变化，请重新选择变更");
	}

	private BusinessException state() {
		return new BusinessException(409, "BRANCH_STATE", "当前分支状态不支持此操作");
	}

	private BusinessException invalid() {
		return new BusinessException(422, "BRANCH_INVALID", "请检查分支名称、变更版本和重复引用");
	}

	private record Reference(String id, long version) {
	}

}
