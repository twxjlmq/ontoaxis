package io.ontoaxis.automation.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.automation.service.ApprovalService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * 固定旧发布快照兼容、依赖顺序、分支和恢复时的字段权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AutomationPlanServiceTest {

	private final AutomationPlanService plan = new AutomationPlanService(mock(AutomationEffectService.class),
			mock(ApprovalService.class));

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
				"", "");
	}

}
