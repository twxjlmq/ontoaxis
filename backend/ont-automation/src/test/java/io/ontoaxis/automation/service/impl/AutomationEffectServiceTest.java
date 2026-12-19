package io.ontoaxis.automation.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.automation.config.AutomationProperties;
import io.ontoaxis.automation.dto.AutomationAdmissionDTO;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.dto.AutomationRunDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.automation.dto.AutomationStepStateDTO;
import io.ontoaxis.automation.dto.AutomationWorkDTO;
import io.ontoaxis.automation.repository.impl.JooqActionReviewRepository;
import io.ontoaxis.automation.repository.impl.JooqAutomationStepRepository;
import io.ontoaxis.automation.security.AutomationExecutionAccess;
import io.ontoaxis.automation.service.ApprovalService;
import io.ontoaxis.basic.service.NotificationService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.dto.ExecutionStartDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.core.service.DatasetPublicationReader;
import io.ontoaxis.core.service.ExecutionRecorder;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.dto.ObjectFilterDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.web.task.TaskLease;
import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 参数绑定、权限恢复、审批对账和通知静默。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AutomationEffectServiceTest {

	private static final String TYPE_ID = "715d477f-509e-4ebd-856c-ec3a373affa5";

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final AuthorizationDataProvider provider = mock(AuthorizationDataProvider.class);

	private final RoleAdmissionLookup roles = mock(RoleAdmissionLookup.class);

	private final IdentityPlatformDirectory directory = mock(IdentityPlatformDirectory.class);

	private final FunctionRegistry functions = mock(FunctionRegistry.class);

	private final ActionExecutionService actions = mock(ActionExecutionService.class);

	private final NotificationService notifications = mock(NotificationService.class);

	private final AutomationEffectService effects = new AutomationEffectService(
			new AutomationExecutionAccess(mock(AuthorizationService.class), provider, roles, directory), functions,
			actions, notifications, mock(io.ontoaxis.object.service.SavedObjectSetReader.class));

	private final AutomationEventDTO event = new AutomationEventDTO(1, "order", 9, "UPDATE", Map.of("price", "8"),
			Map.of(), null);

	/** 动态值只解析一次，函数结果即使形似绑定表达式也按原值传给动作。 */
	@Test
	void bindsFixedInputsAndPreviewsWithoutSubmission() {
		var rule = rule("UPDATE", "$result");
		var target = new ActionDefinitionDTO("edit", "更新订单", "", "ACTIVE", "orderType", "EDIT", "",
				List.of("description"), List.of("description"), Map.of(), "", "", "");
		when(actions.requireDefinition(actor, "action", 3)).thenReturn(target);
		when(actions.publishedDefinition(actor, "action", 3)).thenReturn(target);
		effects.validate(actor, rule);
		verify(functions).validateInputs(actor, "function", 2, rule.inputs().keySet(), Map.of("text", "$id"), Map.of());
		when(functions.execute(actor, "function", 2,
				Map.of("amount", "8", "id", "order", "version", "9", "text", "$id"), LogicCaller.AUTOMATION, Map.of()))
			.thenReturn(new LogicResultDTO(null, "$field.price", List.of(), List.of()));
		String result = effects.compute(actor, rule, event);
		assertThat(effects.submit(actor, rule, event, result, "run", true)).isEqualTo("SUCCEEDED");
		var request = new ActionRequestDTO("run", 3, "order", 9, "", 0, "", 0, Map.of("description", "$field.price"));
		verify(actions).preview(actor, "action", request);
		verify(actions).requireDefinition(actor, "action", 3);
		verify(actions).publishedDefinition(actor, "action", 3);
		verifyNoMoreInteractions(actions);
		verifyNoInteractions(notifications);
	}

	/**
	 * 计数是触发取样值，两个集合在执行时分别使用触发筛选与全部可见范围。
	 */
	@Test
	void passesSetScopeIndependentlyFromSampleAndLiterals() {
		var bindings = Map.of("open", "$set", "orders", "$all." + TYPE_ID, "sample", "$count", "text", "$$set");
		var rule = function("OBJECT_SET", bindings);
		effects.validate(actor, rule);
		verify(functions).validateInputs(actor, "function", 2, bindings.keySet(), Map.of("text", "$set"),
				Map.of("open", TYPE_ID, "orders", TYPE_ID));
		var scope = new ObjectQueryDTO("", List.of(new ObjectFilterDTO("status", "EQ", "open")), "", false, 1, 1);
		var all = new ObjectQueryDTO("", List.of(), "", false, 1, 1);
		var sample = new AutomationEventDTO(1, TYPE_ID, 1, "OBJECT_SET", Map.of("count", "0"), Map.of(), null);
		when(functions.execute(actor, "function", 2, Map.of("sample", "0", "text", "$set"), LogicCaller.AUTOMATION,
				Map.of("open", scope, "orders", all)))
			.thenReturn(new LogicResultDTO(null, "7", List.of(), List.of()));
		assertThat(effects.compute(actor, rule, sample)).isEqualTo("7");
	}

	/**
	 * 单对象触发只允许按原实例标识查询，缺少实例标识时不得放开范围。
	 */
	@Test
	void scopesObjectInputByEventId() {
		var rule = function("OBJECT", Map.of("orders", "$object"));
		effects.validate(actor, rule);
		verify(functions).validateInputs(actor, "function", 2, Set.of("orders"), Map.of(), Map.of("orders", TYPE_ID));
		var match = new ObjectSetStepDTO(ObjectSetOperator.MATCH, "", List.of(), List.of("order"));
		var query = new ObjectQueryDTO("", List.of(), "", false, 1, 1, List.of(match), "");
		when(functions.execute(actor, "function", 2, Map.of(), LogicCaller.AUTOMATION, Map.of("orders", query)))
			.thenReturn(new LogicResultDTO(null, "1", List.of(), List.of()));
		assertThat(effects.compute(actor, rule, event)).isEqualTo("1");
		var missing = new AutomationEventDTO(1, "", 1, "DELETE", Map.of(), Map.of(), null);
		assertThatThrownBy(() -> effects.compute(actor, rule, missing)).isInstanceOf(BusinessException.class);
	}

	/**
	 * 触发来源错误、类型标识损坏和把集合传给动作均被拒绝。
	 */
	@Test
	void rejectsUnsupportedScopesAndActionInputs() {
		for (String value : List.of("$object", "$set", "$all.", "$all.invalid", "$all." + TYPE_ID + ".other")) {
			var invalid = function("TIME", Map.of("orders", value));
			assertThatThrownBy(() -> effects.validate(actor, invalid)).isInstanceOf(BusinessException.class);
			assertThatThrownBy(() -> effects.compute(actor, invalid, event)).isInstanceOf(BusinessException.class);
		}
		verifyNoInteractions(functions);
		var target = new ActionDefinitionDTO("edit", "更新订单", "", "ACTIVE", "orderType", "EDIT", "",
				List.of("description"), List.of("description"), Map.of(), "", "", "");
		when(actions.requireDefinition(actor, "action", 3)).thenReturn(target);
		assertThatThrownBy(() -> effects.validate(actor, rule("UPDATE", "$object")))
			.isInstanceOf(BusinessException.class);
	}

	/**
	 * 后台定时任务即使只恢复上次的集合结果，也不能复用已撤回的读取权限。
	 */
	@Test
	void requiresObjectReadForScheduledFunctions() {
		when(directory.issuer()).thenReturn("issuer");
		when(directory.getUser("owner")).thenReturn(new DirectoryUser("owner", "负责人", null, true));
		var grant = new EffectiveAuthorizationDTO(actor, Set.of(), Set.of("automation:rule:read",
				"automation:rule:execute", "logic:function:read", "logic:function:execute"), Map.of(), Map.of());
		when(provider.loadAuthorization(actor)).thenReturn(grant);
		effects.authorizeWorker(actor, function("TIME", Map.of("text", "$$all." + TYPE_ID)));
		assertThatThrownBy(() -> effects.authorizeWorker(actor, function("TIME", Map.of("orders", "$all." + TYPE_ID))))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> effects.authorizeWorker(actor, scheduledPlan())).isInstanceOf(BusinessException.class);
	}

	/** 自动化按领取记录续接，调度器内部处理的失败也要体现在当前段。 */
	@Test
	void workerTracesAttemptsWithoutLeakingContext() {
		var queue = mock(AutomationQueueService.class);
		var recorder = mock(ExecutionRecorder.class);
		var worker = mock(AutomationEffectService.class);
		var service = new DefaultAutomationService(queue, mock(AutomationStepService.class), worker,
				new AutomationProperties(100, 1, 30, 3, 1, 50), new ExecutionTracer(List.of(recorder)));
		var run = new AutomationRunDTO("run", "rule", 1, "event", 1, "UPDATE", "RUNNING", "", 1, "READY", "NONE",
				"NONE", null, List.of());
		var lease = new TaskLease("run", 1, "AUTOMATION", "rule", actor);
		var source = new ExecutionParentDTO("trace", "action");
		var position = new ExecutionParentDTO("trace", "attempt");
		var start = new ExecutionStartDTO(actor, "AUTOMATION", "rule", 1, "run", "", source);
		var rule = rule("UPDATE", "$result");
		var work = new AutomationWorkDTO(lease, rule, run, 1, 0, "request", source);
		when(recorder.start(start)).thenReturn(position);
		when(queue.claim()).thenReturn(Optional.of(work));
		when(queue.checkpoint(eq(lease), any())).thenReturn(true);
		when(worker.authorizeWorker(actor, rule)).thenAnswer(invocation -> {
			assertThat(ExecutionTracer.current(actor)).isEqualTo(position);
			throw new BusinessException(403, "EXECUTION_DENIED", "已撤权");
		});
		service.dispatch();
		verify(recorder).finish(eq(start), eq(position), anyLong(), eq("EXECUTION_DENIED"), any(), any());
		assertThat(ExecutionTracer.current(actor)).isNull();
	}

	/**
	 * 逐步恢复不能在聚合属性失效后继续引用旧的函数结果，也不重复执行函数。
	 */
	@Test
	void revalidatesSavedAggregationBeforeRestoringOutput() {
		var queue = mock(AutomationQueueService.class);
		var repository = mock(JooqAutomationStepRepository.class);
		var steps = new AutomationStepService(queue, mock(AutomationPlanService.class), effects,
				mock(ApprovalService.class), mock(AutomationProperties.class), repository);
		var run = new AutomationRunDTO("run", "rule", 1, "event", 1, "TIME", "RUNNING", "", 1, "SUCCEEDED", "NONE",
				"NONE", null, List.of());
		var work = new AutomationWorkDTO(null, scheduledPlan(), run, 1, 0, "", null);
		when(queue.admit(actor, work)).thenReturn(new AutomationAdmissionDTO(event, ""));
		when(repository.states("run")).thenReturn(List.of(new AutomationStepStateDTO(1, "id", "SUCCEEDED", "7", null),
				new AutomationStepStateDTO(2, "consumer", "READY", null, null)));
		var denied = new BusinessException(403, "LOGIC_DENIED", "对象属性不可用");
		when(functions.validateInputs(actor, "function", 2, Set.of("orders"), Map.of(), Map.of("orders", TYPE_ID)))
			.thenThrow(denied);
		assertThatThrownBy(() -> steps.execute(actor, work)).isSameAs(denied);
		verify(functions).validateInputs(actor, "function", 2, Set.of("orders"), Map.of(), Map.of("orders", TYPE_ID));
		verifyNoMoreInteractions(functions);
	}

	/**
	 * @return 固定对象类型的定时多步骤定义
	 */
	private AutomationDefinitionDTO scheduledPlan() {
		var step = new AutomationStepDTO("a", "统计", "FUNCTION", "function", 2, Map.of("orders", "$all." + TYPE_ID),
				false, "", List.of(), "", "", false);
		var consumer = new AutomationStepDTO("b", "通知", "NOTIFY", "", 0, Map.of(), false, "通知", List.of(), "a", "7",
				false);
		return new AutomationDefinitionDTO("定时", "", "TIME", "", "TIME", "EVERY", "", "ALWAYS", "", "", 0, Map.of(),
				false, "", 0, Map.of(), "", null, 0, List.of(step, consumer));
	}

	/**
	 * @param trigger 来源类别
	 * @param bindings 函数输入
	 * @return 单函数定义
	 */
	private AutomationDefinitionDTO function(String trigger, Map<String, String> bindings) {
		return new AutomationDefinitionDTO("统计", "", trigger, TYPE_ID, trigger, "EVERY", "status", "EQ", "open",
				"function", 2, bindings, false, "", 0, Map.of(), "", null, 0, List.of());
	}

	/** 恢复时查询已绑定审批的动作状态，通知静默不影响审核结论。 */
	@Test
	void recoversApprovalAndNotificationIndependently() {
		var rule = rule("UPDATE", "$result");
		var target = new ActionDefinitionDTO("edit", "更新订单", "", "ACTIVE", "orderType", "EDIT", "",
				List.of("description"), List.of("description"), Map.of(), "", "", "");
		when(actions.publishedDefinition(actor, "action", 3)).thenReturn(target);
		var request = new ActionRequestDTO("run", 3, "order", 9, "", 0, "", 0, Map.of("description", ""));
		when(actions.submitAutomated(actor, "action", request))
			.thenReturn(new ActionRunDTO("run", "action", "编辑", 3, "PENDING", "", null, null));
		when(actions.approvalStatus(actor, "action", 3, "run")).thenReturn("SUCCEEDED");
		assertThat(effects.submit(actor, rule, event, "", "run", false)).isEqualTo("PENDING");
		assertThat(effects.pendingStatus(actor, rule, "run")).isEqualTo("SUCCEEDED");
		verify(actions).publishedDefinition(actor, "action", 3);
		verify(actions).submitAutomated(actor, "action", request);
		verify(actions).approvalStatus(actor, "action", 3, "run");
		verifyNoMoreInteractions(actions);
		when(notifications.notifyAutomationOwner(actor, "run", "提醒")).thenReturn(false);
		assertThat(effects.notifyOwner(actor, rule, "run")).isEqualTo("SKIPPED");
		verifyNoInteractions(functions);
	}

	/** 解析失败不允许将缺值当作清空属性的命令。 */
	@Test
	void rejectsMissingInputsAndAmbiguousActions() {
		var missing = new AutomationEventDTO(1, "order", 9, "UPDATE", Map.of(), Map.of(), null);
		assertThatThrownBy(() -> effects.compute(actor, rule("UPDATE", "$result"), missing))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(functions);
		var target = new ActionDefinitionDTO("edit", "更新订单", "", "ACTIVE", "orderType", "EDIT", "",
				List.of("description"), List.of("description"), Map.of(), "", "", "");
		when(actions.requireDefinition(actor, "action", 3)).thenReturn(target);
		assertThatThrownBy(() -> effects.validate(actor, rule("ANY", "$result"))).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> effects.validate(actor, rule("UPDATE", "$unsupported")))
			.isInstanceOf(BusinessException.class);
	}

	/** 单步预检与多步执行分别使用事件版本和上步写回版本，关联元数据不混入属性参数。 */
	@Test
	void linkUsesBoundTargetAndIndependentSourceVersion() {
		var action = relation("LINK");
		var rule = relationRule(Map.of("$targetId", TYPE_ID, "$targetVersion", "$field.price"));
		when(actions.requireDefinition(actor, "action", 3)).thenReturn(action);
		when(actions.publishedDefinition(actor, "action", 3)).thenReturn(action);
		effects.validate(actor, rule);
		effects.submit(actor, rule, event, "", "preview", true);
		verify(actions).preview(actor, "action",
				new ActionRequestDTO("preview", 3, "order", 9, TYPE_ID, 8, "", 0, Map.of()));
		effects.action(actor, rule, event, "run", 10, false);
		verify(actions).submitAutomated(actor, "action",
				new ActionRequestDTO("run", 3, "order", 10, TYPE_ID, 8, "", 0, Map.of()));
	}

	/** 多步解除关联保留两端和关联的预期版本。等待动作审批后只对账，不重复提交。 */
	@Test
	void unlinkChecksFieldsAndResumesOriginalRequest() {
		var bindings = Map.of("$targetId", "$field.customer", "$targetVersion", "7", "$linkId", "$field.link",
				"$linkVersion", "4");
		var step = new AutomationStepDTO("unlink", "解除关联", "ACTION", "action", 3, bindings, false, "", List.of(), "",
				"", false);
		var notice = new AutomationStepDTO("notify", "提醒", "NOTIFY", "", 0, Map.of(), false, "提醒", List.of(), "", "",
				false);
		var rule = new AutomationDefinitionDTO("解除关联", "", "OBJECT", "orderType", "UPDATE", "EVERY", "", "ALWAYS", "",
				"", 0, Map.of(), false, "", 0, Map.of(), "", null, 0, List.of(step, notice));
		var plan = new AutomationPlanService(effects, mock(ApprovalService.class), null, mock(ObjectEventFeed.class));
		var action = relation("UNLINK");
		when(actions.requireDefinition(actor, "action", 3)).thenReturn(action);
		when(actions.publishedDefinition(actor, "action", 3)).thenReturn(action);
		assertThatThrownBy(() -> plan.validate(actor, rule, Set.of("customer"))).isInstanceOf(BusinessException.class);
		plan.validate(actor, rule, Set.of("customer", "link"));
		String linkId = "867598fc-c10b-48df-82cc-ef6afecd2a62";
		var linked = new AutomationEventDTO(1, "order", 9, "UPDATE", Map.of("customer", TYPE_ID, "link", linkId),
				Map.of(), null);
		var bound = plan.bind(rule, step, Map.of());
		var request = new ActionRequestDTO("run", 3, "order", 9, TYPE_ID, 7, linkId, 4, Map.of());
		when(actions.submitAutomated(actor, "action", request))
			.thenReturn(new ActionRunDTO("run", "action", "解除关联", 3, "PENDING", "", null, null));
		when(actions.automatedRun(actor, "action", 3, "run"))
			.thenReturn(new ActionRunDTO("run", "action", "解除关联", 3, "SUCCEEDED", "", null, null));
		assertThat(effects.action(actor, bound, linked, "run", 9, false).status()).isEqualTo("PENDING");
		assertThat(effects.action(actor, bound, event, "run", 9, true).status()).isEqualTo("SUCCEEDED");
		verify(actions).submitAutomated(actor, "action", request);
	}

	/** 目标字段只接受常量与可见事件属性，版本越界、标识错误和额外绑定均不可执行。 */
	@Test
	void rejectsInvalidRelationBindingsAtPublishAndExecution() {
		var action = relation("LINK");
		when(actions.requireDefinition(actor, "action", 3)).thenReturn(action);
		when(actions.publishedDefinition(actor, "action", 3)).thenReturn(action);
		for (var invalid : List.of(Map.of("$targetVersion", "1"), Map.of("$targetId", "a", "$targetVersion", "1"),
				Map.of("$targetId", TYPE_ID, "$targetVersion", "0"),
				Map.of("$targetId", TYPE_ID, "$targetVersion", "9223372036854775808"),
				Map.of("$targetId", TYPE_ID, "$targetVersion", "$version"),
				Map.of("$targetId", TYPE_ID, "$targetVersion", "3", "$linkId", TYPE_ID))) {
			assertThatThrownBy(() -> effects.validate(actor, relationRule(invalid)))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(422));
		}
		var invalidEvent = relationRule(Map.of("$targetId", "$field.price", "$targetVersion", "2"));
		assertThatThrownBy(() -> effects.submit(actor, invalidEvent, event, "", "run", false))
			.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(422));
		when(actions.requireDefinition(actor, "action", 3)).thenReturn(relation("UNLINK"));
		assertThatThrownBy(() -> effects.validate(actor, invalidEvent)).isInstanceOf(BusinessException.class);
	}

	/** 动作审批恢复要求来源字段仍然可见，不复用已被收回的关联标识。 */
	@Test
	void approvalRechecksRelationBindings() {
		var access = mock(AutomationExecutionAccess.class);
		var reviews = mock(JooqActionReviewRepository.class);
		var feed = mock(ObjectEventFeed.class);
		var gate = new DefaultActionApprovalGate(reviews, mock(ActionReviewerService.class), access, feed,
				mock(DatasetPublicationReader.class));
		var rule = relationRule(Map.of("$targetId", "$field.customer", "$targetVersion", "7"));
		var request = new ActionRunDTO("run", "action", "关联", 3, "PENDING", "", null, null);
		when(reviews.findAutomation(actor, "run", "action")).thenReturn(Optional.of(rule));
		when(access.authorizeWorker(actor, rule)).thenReturn(actor);
		when(feed.properties(actor, "orderType")).thenReturn(Set.of("price"), Set.of("customer"));
		when(feed.restrictedHistory(actor, "orderType")).thenReturn(true);
		assertThatThrownBy(() -> gate.requireApplicant(actor, request)).isInstanceOfSatisfying(BusinessException.class,
				ex -> assertThat(ex.code()).isEqualTo("AUTOMATION_SOURCE_DENIED"));
		assertThatThrownBy(() -> gate.requireApplicant(actor, request)).isInstanceOfSatisfying(BusinessException.class,
				ex -> assertThat(ex.code()).isEqualTo("AUTOMATION_HISTORY_DENIED"));
	}

	private ActionDefinitionDTO relation(String effect) {
		return new ActionDefinitionDTO("relation", "关联", "", "ACTIVE", "orderType", effect, "link", List.of(),
				List.of(), Map.of(), "", "", "");
	}

	private AutomationDefinitionDTO relationRule(Map<String, String> bindings) {
		return new AutomationDefinitionDTO("关联", "", "OBJECT", "orderType", "UPDATE", "EVERY", "", "ALWAYS", "", "", 0,
				Map.of(), false, "action", 3, bindings, "", null, 0, List.of());
	}

	/** 后台每次重新检查权限和停用状态，不复用领取时的授权。 */
	@Test
	void checksPermissionsOnEveryAttempt() {
		when(directory.issuer()).thenReturn("issuer");
		when(directory.getUser("owner")).thenReturn(new DirectoryUser("owner", "负责人", null, true));
		var grant = new EffectiveAuthorizationDTO(actor, Set.of(),
				Set.of("automation:rule:read", "automation:rule:execute", "object:type:read", "object:instance:read",
						"logic:function:read", "logic:function:execute", "object:action:read", "object:action:execute",
						"object:link:read"),
				Map.of(), Map.of());
		var revoked = new EffectiveAuthorizationDTO(actor, Set.of(), Set.of(), Map.of(), Map.of());
		when(provider.loadAuthorization(actor)).thenReturn(grant, revoked, grant);
		when(roles.isSuspended("issuer", "owner")).thenReturn(false, false, true);
		var rule = rule("UPDATE", "$result");
		effects.authorize(actor, rule);
		assertThatThrownBy(() -> effects.authorize(actor, rule)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> effects.authorize(actor, rule)).isInstanceOf(BusinessException.class);
		verifyNoInteractions(actions, functions, notifications);
	}

	/** 逐项撤回助手或模型权限，已授权的规则也不能继续由后台执行。 */
	@Test
	void checksEveryAgentPermissionOnResume() {
		when(directory.issuer()).thenReturn("issuer");
		when(directory.getUser("owner")).thenReturn(new DirectoryUser("owner", "负责人", null, true));
		var agent = new AutomationStepDTO("chat", "助手", "AGENT", "id", 2, Map.of("question", "检查"), false, "",
				List.of(), "", "", true);
		var definition = new AutomationDefinitionDTO("订单", "", "OBJECT", "source", "CREATE", "EVERY", "", "ALWAYS", "",
				"", 0, Map.of(), false, "", 0, Map.of(), "", null, 0, List.of(agent));
		var permissions = Set.of("automation:rule:read", "automation:rule:execute", "object:type:read",
				"object:instance:read", "aip:agent:read", "aip:agent:execute", "system:llm-provider:execute");
		when(provider.loadAuthorization(actor))
			.thenReturn(new EffectiveAuthorizationDTO(actor, Set.of(), permissions, Map.of(), Map.of()));
		assertThat(effects.authorizeWorker(actor, definition)).isEqualTo(actor);
		for (var removed : List.of("aip:agent:read", "aip:agent:execute", "system:llm-provider:execute")) {
			var reduced = new java.util.HashSet<>(permissions);
			reduced.remove(removed);
			when(provider.loadAuthorization(actor))
				.thenReturn(new EffectiveAuthorizationDTO(actor, Set.of(), reduced, Map.of(), Map.of()));
			assertThatThrownBy(() -> effects.authorizeWorker(actor, definition))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
		}
	}

	/** 在审核人请求中仍按原发起人校验自动化资格，手工动作跳过额外检查。 */
	@Test
	void approvedAutomationRechecksOwnerOutsideReviewerGrant() {
		var reviewerGrant = mock(AuthorizationService.class);
		var access = new AutomationExecutionAccess(reviewerGrant, provider, roles, directory);
		var reviews = mock(JooqActionReviewRepository.class);
		var objects = mock(ObjectEventFeed.class);
		var gate = new DefaultActionApprovalGate(reviews, mock(ActionReviewerService.class), access, objects,
				mock(DatasetPublicationReader.class));
		var request = new ActionRunDTO("run", "action", "编辑", 3, "PENDING", "", null, null);
		var rule = rule("UPDATE", "$result");
		when(reviews.findAutomation(actor, "run", "action")).thenReturn(Optional.empty(), Optional.of(rule));
		when(directory.issuer()).thenReturn("issuer");
		when(directory.getUser("owner")).thenReturn(new DirectoryUser("owner", "负责人", null, true));
		when(provider.loadAuthorization(actor))
			.thenReturn(new EffectiveAuthorizationDTO(actor, Set.of(), Set.of(), Map.of(), Map.of()));
		var previous = RequestContextHolder.getRequestAttributes();
		var requestContext = new ServletRequestAttributes(new MockHttpServletRequest());
		RequestContextHolder.setRequestAttributes(requestContext);
		try {
			gate.requireApplicant(actor, request);
			verifyNoInteractions(directory, provider);
			assertThatThrownBy(() -> gate.requireApplicant(actor, request))
				.isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.status()).isEqualTo(403));
			verify(provider).loadAuthorization(actor);
			verifyNoInteractions(reviewerGrant, objects);
		}
		finally {
			RequestContextHolder.setRequestAttributes(previous);
			requestContext.requestCompleted();
		}
	}

	/**
	 * @param kind 对象事件种类
	 * @param description 动作参数绑定
	 * @return 固定的函数和动作调用规则
	 */
	private AutomationDefinitionDTO rule(String kind, String description) {
		return new AutomationDefinitionDTO("自动化", "", "OBJECT", "orderType", kind, "EVERY", "", "ALWAYS", "",
				"function", 2, Map.of("amount", "$field.price", "text", "$$id", "id", "$id", "version", "$version"),
				false, "action", 3, Map.of("description", description), "提醒", null, 0, java.util.List.of());
	}

}
