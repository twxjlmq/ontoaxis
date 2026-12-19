package io.ontoaxis.automation.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.automation.service.AutomationAgentGateway;
import io.ontoaxis.automation.service.ApprovalService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.service.ObjectEventFeed;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 固定旧发布快照兼容、依赖顺序、分支和恢复时的字段权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AutomationPlanServiceTest {

	private final AutomationEffectService effects = mock(AutomationEffectService.class);

	private final AutomationAgentGateway gateway = mock(AutomationAgentGateway.class);

	private final ObjectEventFeed objects = mock(ObjectEventFeed.class);

	private final AutomationPlanService plan = new AutomationPlanService(effects, mock(ApprovalService.class), gateway,
			objects);

	/** 旧的 JSONB 中没有新增字段，使用仓库相同的 Jackson 默认配置。 */
	@Test
	void readsOldRelease() {
		var rule = new JsonMapper().readValue("""
				{"name":"订单","description":"","triggerType":"OBJECT","sourceId":"source","eventKind":"CREATE",
				"matchMode":"EVERY","field":"","operator":"ALWAYS","expected":"","functionId":"","functionRelease":0,
				"inputs":{},"requireTrue":false,"actionId":"","actionVersion":0,"parameters":{},"notification":"调用完成"}
				""", AutomationDefinitionDTO.class);
		assertThat(rule.steps()).isEmpty();
		assertThat(rule.cooldownSeconds()).isZero();
		assertThat(rule.schedule()).isNull();
	}

	/** 未命中的上游分支不会导致无效重试。函数的输出不会被再次解释成参数表达式。 */
	@Test
	void skipsMissingDependencyAndEscapesDynamicInput() {
		var step = step("target", "$step.previous");
		assertThat(plan.selected(step, Map.of())).isFalse();
		var outputs = Map.of("previous", "$field.hidden");
		assertThat(plan.selected(step, outputs)).isTrue();
		assertThat(plan.bind(rule(step), step, outputs).inputs()).containsEntry("input", "$$field.hidden");
	}

	/** 拒绝向前引用、循环及重复编码。 */
	@Test
	void validatesOrderAndKeys() {
		var actor = new AuthenticatedIdentity("issuer", "user", "user");
		var first = step("first", "value");
		var next = step("next", "$step.first");
		plan.validate(actor, rule(first, next), Set.of());
		for (var invalid : List.of(rule(next, first), rule(first, first), rule(step("loop", "$step.loop")))) {
			assertThatThrownBy(() -> plan.validate(actor, invalid, Set.of())).isInstanceOf(BusinessException.class);
		}
	}

	/** 无人值守调用须显式授权，助手经计算步骤传递的答复也不能驱动动作。 */
	@Test
	void preventsUnconfirmedAgentAndIndirectActions() {
		var actor = new AuthenticatedIdentity("issuer", "user", "user");
		var draft = new AutomationStepDTO("chat", "助手", "AGENT", "id", 2, Map.of("question", "检查"), false, "",
				List.of(), "", "", false);
		assertThatThrownBy(() -> plan.validate(actor, rule(draft), Set.of())).isInstanceOf(BusinessException.class)
			.hasMessageContaining("请确认无人值守");
		var confirmed = new AutomationStepDTO("chat", "助手", "AGENT", "id", 2, draft.bindings(), false, "", List.of(),
				"", "", true);
		var transform = step("compute", "$step.chat");
		plan.validate(actor, rule(confirmed, transform), Set.of());
		var action = new AutomationStepDTO("write", "更新", "ACTION", "id", 1, Map.of(), false, "", List.of(), "compute",
				"true", false);
		assertThatThrownBy(() -> plan.validate(actor, rule(confirmed, transform, action), Set.of()))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("助手输出不能用于动作");
	}

	/** 前序函数完成后撤销来源权限，即使领取时已取得字段值也不能交给助手。 */
	@Test
	void rechecksWorkerBeforeSendingEventFields() {
		var actor = new AuthenticatedIdentity("issuer", "user", "user");
		var agent = new AutomationStepDTO("chat", "助手", "AGENT", "id", 2,
				Map.of("question", "$step.compute", "var.编号", "$field.code"), false, "", List.of(), "", "", true);
		var rule = rule(step("compute", "输入"), agent);
		var event = new AutomationEventDTO(1, "order", 1, "CREATE", Map.of("code", "42"), Map.of(), null);
		var bound = plan.bind(rule, agent, Map.of("compute", "检查"));
		when(effects.authorizeWorker(actor, rule)).thenReturn(actor)
			.thenThrow(new BusinessException(403, "AUTOMATION_DENIED", "来源权限已撤销"));
		when(objects.properties(actor, "source")).thenReturn(Set.of("other"));
		assertThatThrownBy(() -> plan.answer(actor, rule, agent, bound, event, "hidden")).isInstanceOfSatisfying(
				BusinessException.class, error -> assertThat(error.code()).isEqualTo("AUTOMATION_SOURCE_DENIED"));
		assertThatThrownBy(() -> plan.answer(actor, rule, agent, bound, event, "request")).isInstanceOfSatisfying(
				BusinessException.class, error -> assertThat(error.code()).isEqualTo("AUTOMATION_DENIED"));
		verifyNoInteractions(gateway);
	}

	/** 当前仍能查到属性名，也不能说明旧取值仍然可见。 */
	@Test
	void refusesOutputsDerivedFromRestrictedRows() {
		var actor = new AuthenticatedIdentity("issuer", "user", "user");
		when(objects.restrictedHistory(actor, "source")).thenReturn(true);
		for (String value : List.of("$field.name", "$object", "$all.source", "$set", "$id", "$version")) {
			var previous = step("a", value);
			assertThatThrownBy(() -> plan.requireReusableOutput(actor, rule(previous), previous))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo("AUTOMATION_HISTORY_DENIED"));
		}
		var text = step("a", "$$field.name");
		plan.requireReusableOutput(actor, rule(text), text);
	}

	/** 即便消息是常量，助手内部读取对象的工具也必须重新授权。 */
	@Test
	void checksStoredAgentAnswerBeforeForwarding() {
		var actor = new AuthenticatedIdentity("issuer", "user", "user");
		var step = new AutomationStepDTO("chat", "助手", "AGENT", "id", 2, Map.of("question", "检查"), false, "", List.of(),
				"", "", true);
		var revoked = new BusinessException(403, "AGENT_HISTORY_DENIED", "旧答复已不可用");
		org.mockito.Mockito.doThrow(revoked).when(gateway).requireReusableAnswer(actor, "id", 2);
		assertThatThrownBy(() -> plan.requireReusableOutput(actor, rule(step), step)).isSameAs(revoked);
	}

	/** 等待审批期间收回的字段不能经历史输出传给动作。 */
	@Test
	void blocksRevokedProperty() {
		var rule = rule(step("first", "$field.secret"), step("later", "$step.first"));
		AutomationPlanService.requireVisible(rule, Set.of("secret"));
		assertThatThrownBy(() -> AutomationPlanService.requireVisible(rule, Set.of("other")))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("属性");
	}

	/**
	 * @return 测试规则
	 */
	private AutomationDefinitionDTO rule(AutomationStepDTO... steps) {
		return new AutomationDefinitionDTO("订单", "", "OBJECT", "source", "CREATE", "EVERY", "", "ALWAYS", "", "", 0,
				Map.of(), false, "", 0, Map.of(), "", null, 0, List.of(steps));
	}

	/**
	 * @return 固定输入函数
	 */
	private AutomationStepDTO step(String key, String input) {
		return new AutomationStepDTO(key, key, "FUNCTION", "function", 1, Map.of("input", input), false, "", List.of(),
				"", "", false);
	}

}
