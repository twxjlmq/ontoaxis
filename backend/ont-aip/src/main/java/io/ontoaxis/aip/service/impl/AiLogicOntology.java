package io.ontoaxis.aip.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import io.ontoaxis.aip.dto.AiLogicBlockDTO;
import io.ontoaxis.aip.dto.AiLogicEditDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ActionTypeDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.OntologyEditDTO;
import io.ontoaxis.object.dto.OntologyReadDTO;
import io.ontoaxis.object.service.ActionTypeReader;
import io.ontoaxis.object.service.OntologySimulationService;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 将固定动作块转为隔离场景命令。仅显式请求的正式运行可暂存未提交计划，确认接口不接收客户端传回的动作值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class AiLogicOntology {

	private static final SafeLogger LOG = SafeLogger.getLogger(AiLogicOntology.class);

	private static final long TTL = TimeUnit.MINUTES.toNanos(5);

	private static final int CAPACITY = 64;

	private final ExecutionTracer executionTracer;

	private final AgentAccess access;

	private final ActionTypeReader actions;

	private final OntologySimulationService scenarios;

	private final Map<String, Preview> pending = new HashMap<>();

	/**
	 * @param executionTracer 原始执行位置
	 * @param access 资源授权
	 * @param actions 当前动作签名
	 * @param scenarios 本体隔离和提交
	 */
	public AiLogicOntology(AgentAccess access, ActionTypeReader actions, OntologySimulationService scenarios,
			ExecutionTracer executionTracer) {
		this.executionTracer = executionTracer;
		this.access = access;
		this.actions = actions;
		this.scenarios = scenarios;
	}

	/** 校验当前版本及参数签名，禁止把任意模型字段直接当作动作配置。 */
	void validate(AuthenticatedIdentity actor, AiLogicBlockDTO block, Set<String> precedingActions) {
		this.access.require(actor, "object:type:read", "object:instance:read");
		if ("OBJECT_READ".equals(block.kind())) {
			this.scenarios.validateProperty(actor, block.resourceId(), block.version(), block.prompt());
			return;
		}
		this.access.require(actor, "object:action:read", "object:action:execute", "object:link:read");
		ActionDefinitionDTO definition = action(actor, block);
		Set<String> allowed = new HashSet<>(definition.parameters());
		Set<String> required = new HashSet<>(definition.required());
		required.removeAll(definition.defaults().keySet());
		if (!"CREATE".equals(definition.effect()))
			reference(block, "object", precedingActions, allowed, required);
		if (Set.of("LINK", "UNLINK").contains(definition.effect()))
			reference(block, "target", precedingActions, allowed, required);
		if ("UNLINK".equals(definition.effect()))
			reference(block, "link", precedingActions, allowed, required);
		if (!allowed.containsAll(block.bindings().keySet()) || !block.bindings().keySet().containsAll(required))
			throw invalid("请核对动作必填参数、对象及版本绑定");
	}

	/** 已执行动作的引用跟随场景版本，外部标识必须同时给出版本。 */
	private void reference(AiLogicBlockDTO block, String field, Set<String> preceding, Set<String> allowed,
			Set<String> required) {
		String id = "$" + field + "Id";
		String version = "$" + field + "Version";
		allowed.add(id);
		required.add(id);
		if (!preceding.contains(block.bindings().get(id))) {
			allowed.add(version);
			required.add(version);
		}
	}

	/** 动作发布后变更时，要求设计人显式更新版本。 */
	private ActionDefinitionDTO action(AuthenticatedIdentity actor, AiLogicBlockDTO block) {
		ActionTypeDTO type = this.actions.availableDetail(actor, block.resourceId(), 0);
		if (type.version() != block.version() || "DEPRECATED".equals(type.definition().status()))
			throw new BusinessException(409, "AI_LOGIC_ACTION_CHANGED", "动作版本或状态已变化，请重新配置步骤");
		return type.definition();
	}

	/** 每次调用独享一份命令序列，重放时核对已有步骤的效果。 */
	String evaluate(AuthenticatedIdentity actor, Plan plan, AiLogicBlockDTO block, Map<String, String> values) {
		if ("OBJECT_READ".equals(block.kind())) {
			String id = values.get("$objectId");
			if (id.isBlank())
				throw invalid("请选择需要读取的对象");
			ObjectInstanceDTO item = this.scenarios.read(actor, plan.commands, block.resourceId(), id, 0);
			plan.reads.add(new OntologyReadDTO(plan.commands.size(), block.resourceId(), id, item.version()));
			return item.properties().getOrDefault(block.prompt(), "");
		}
		ActionDefinitionDTO action = action(actor, block);
		Map<String, String> fields = new HashMap<>(values);
		fields.keySet().removeIf(key -> key.startsWith("$"));
		ActionRequestDTO command = new ActionRequestDTO(UUID.randomUUID().toString(), block.version(),
				values.getOrDefault("$objectId", ""), version(values, "object"), values.getOrDefault("$targetId", ""),
				version(values, "target"), values.getOrDefault("$linkId", ""), version(values, "link"),
				Map.copyOf(fields));
		var edit = new OntologyEditDTO(block.resourceId(), command, plan.preparedSteps);
		var next = new ArrayList<>(plan.commands);
		next.add(edit);
		List<ActionResultDTO> replay = this.scenarios.simulate(actor, List.copyOf(next));
		if (!replay.subList(0, plan.results.size()).equals(plan.results))
			throw new BusinessException(409, "AI_LOGIC_EDIT_CHANGED", "已预览的变更发生变化，请重新运行");
		plan.commands.add(edit);
		plan.results = replay;
		plan.approval |= !action.reviewer().isBlank();
		ActionResultDTO result = replay.getLast();
		plan.edits.add(new AiLogicEditDTO(block.name(), block.resourceId(), action.name(), action.effect(),
				result.objectId(), command.targetId(), result.linkId(), result.before(), result.after()));
		LOG.debug("模拟本体编辑完成 step={} effect={} count={}", block.name(), action.effect(), plan.commands.size());
		return "@" + plan.commands.size();
	}

	/** 禁止外部输入使用零版本冒充上游动作输出。 */
	private long version(Map<String, String> values, String field) {
		String raw = values.get("$" + field + "Version");
		if (raw == null)
			return 0;
		try {
			long version = Long.parseLong(raw);
			if (version > 0)
				return version;
		}
		catch (NumberFormatException failure) {
			LOG.debug("动作版本格式无效 field={}", field);
		}
		throw invalid("对象和关联版本必须为正整数");
	}

	/** 只向对象模块提供同步调用边界，不在模型请求期间持有事务。 */
	<T> T isolated(AuthenticatedIdentity actor, Supplier<T> work) {
		return this.scenarios.isolated(actor, work);
	}

	/** 将各个短事务的输出与同一快照重放的结果比较，拒绝混合版本。 */
	void verify(AuthenticatedIdentity actor, Plan plan) {
		if (!plan.commands.isEmpty() || !plan.reads.isEmpty())
			this.scenarios.verify(actor, plan.commands, plan.results, plan.reads);
		plan.revision = this.scenarios.revision(actor);
	}

	/** 缓存至多五分钟。满载时拒绝新计划，不挤掉其他用户待确认的编辑。 */
	synchronized String remember(AuthenticatedIdentity actor, String id, long release, String requestId, Plan plan) {
		if (plan.approval || plan.commands.isEmpty())
			return null;
		expirePreviews();
		long now = System.nanoTime();
		if (this.pending.size() >= CAPACITY)
			throw new BusinessException(429, "AI_LOGIC_PREVIEW_LIMIT", "待确认预览过多，请稍后重试");
		String token = UUID.randomUUID().toString();
		this.pending.put(token, new Preview(actor.issuer(), actor.subject(), id, release, requestId, now, plan,
				ExecutionTracer.current(actor)));
		LOG.debug("已暂存待确认的本体预览 requestId={} size={}", requestId, this.pending.size());
		return token;
	}

	/** 空闲时也释放过期的动作参数，不依赖下一次预览触发清理。 */
	@Scheduled(fixedDelay = 60000)
	synchronized void expirePreviews() {
		long now = System.nanoTime();
		if (this.pending.values().removeIf(item -> now - item.created() >= TTL))
			LOG.debug("清理过期本体预览 remaining={}", this.pending.size());
	}

	/** 先一次性领取，再进入独立提交事务。任何异常均需重新预览。 */
	List<AiLogicEditDTO> commit(AuthenticatedIdentity actor, String id, long release, String requestId, String token) {
		Preview preview = take(actor, id, release, requestId, token);
		return executionTracer.call(actor, "AI_LOGIC", id, release, requestId, preview.origin(),
				() -> submit(actor, requestId, preview.plan()));
	}

	private List<AiLogicEditDTO> submit(AuthenticatedIdentity actor, String requestId, Plan plan) {
		List<ActionResultDTO> results = this.scenarios.commit(actor, plan.commands, plan.results, plan.reads,
				plan.revision);
		List<AiLogicEditDTO> edits = new ArrayList<>();
		for (int i = 0; i < results.size(); i++) {
			ActionResultDTO result = results.get(i);
			AiLogicEditDTO edit = plan.edits.get(i);
			String target = edit.targetId();
			if (target.startsWith("@"))
				target = results.get(Integer.parseInt(target.substring(1)) - 1).objectId();
			edits.add(new AiLogicEditDTO(edit.block(), edit.actionId(), edit.actionName(), edit.effect(),
					result.objectId(), target, result.linkId(), result.before(), result.after()));
		}
		LOG.info("提交本体编辑完成 requestId={} edits={}", requestId, results.size());
		return List.copyOf(edits);
	}

	/** 凭据只匹配发起人的原始发布版和运行记录。 */
	private synchronized Preview take(AuthenticatedIdentity actor, String id, long release, String requestId,
			String token) {
		Preview item = this.pending.get(token);
		if (item == null || System.nanoTime() - item.created() >= TTL || !item.issuer().equals(actor.issuer())
				|| !item.subject().equals(actor.subject()) || !item.id().equals(id) || item.release() != release
				|| !item.requestId().equals(requestId))
			throw new BusinessException(409, "AI_LOGIC_PREVIEW_INVALID", "预览不存在、已过期或与当前运行不匹配，请重新运行");
		return this.pending.remove(token);
	}

	/** 只返回固定错误文本。 */
	private BusinessException invalid(String message) {
		return new BusinessException(422, "AI_LOGIC_EDIT_INVALID", message);
	}

	/** 仅保存正式版待确认的计划，令牌作为索引，不进入日志或评估记录。 */
	private record Preview(String issuer, String subject, String id, long release, String requestId, long created,
			Plan plan, ExecutionParentDTO origin) {
	}

	/** 本次调用独有的模拟状态，编辑块完成后不再追加。 */
	static final class Plan {

		private final List<OntologyEditDTO> commands = new ArrayList<>();

		private final List<OntologyReadDTO> reads = new ArrayList<>();

		private final List<AiLogicEditDTO> edits = new ArrayList<>();

		private List<ActionResultDTO> results = List.of();

		private boolean approval;

		private Long revision;

		private int preparedSteps;

		/** 只开放已经执行成功的准备动作。后续目标动作不属于此范围。 */
		void prepared() {
			this.preparedSteps = this.commands.size();
		}

		/** 只交付快照，不向调用方暴露可执行的命令。 */
		List<AiLogicEditDTO> edits() {
			return List.copyOf(this.edits);
		}

	}

}
