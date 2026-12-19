package io.ontoaxis.automation.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.automation.repository.impl.JooqActionReviewRepository;
import io.ontoaxis.automation.security.AutomationExecutionAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.DatasetPublicationReader;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.service.ObjectEventFeed;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 审批回调独立消费已保存的动作参数，须按原申请人再次核对全部有效依赖。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class DefaultActionApprovalGateTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "applicant", "申请人");

	private final ActionRunDTO request = new ActionRunDTO("run", "action", "创建客户", 3, "PENDING", "", null, null);

	private final JooqActionReviewRepository reviews = mock(JooqActionReviewRepository.class);

	private final AutomationExecutionAccess access = mock(AutomationExecutionAccess.class);

	private final ObjectEventFeed objects = mock(ObjectEventFeed.class);

	private final DefaultActionApprovalGate gate = new DefaultActionApprovalGate(reviews,
			mock(ActionReviewerService.class), access, objects, mock(DatasetPublicationReader.class));

	@Test
	void rejectsOldPhoneEvenWhenFieldRemainsVisible() {
		var rule = rule("OBJECT", Map.of(), Map.of("mobile", "$field.phone"), List.of());
		prepare(rule);
		when(objects.properties(actor, "source")).thenReturn(Set.of("phone"));
		when(objects.restrictedHistory(actor, "source")).thenReturn(true);
		expectDenied();
	}

	@Test
	void rejectsOldLegacyAggregateEvenForATimeTrigger() {
		var rule = rule("TIME", Map.of("orders", "$all.orders"), Map.of("result", "$result"), List.of());
		prepare(rule);
		when(objects.restrictedHistory(actor, "orders")).thenReturn(true);
		expectDenied();
	}

	@Test
	void checksIndirectBindingsAndConditionsWithoutReplayingFunctions() {
		var query = step("q", "FUNCTION", "$all.orders", "");
		var transform = step("compute", "FUNCTION", "$step.q", "");
		var write = step("write", "ACTION", "constant", "compute");
		var rule = rule("TIME", Map.of(), Map.of(), List.of(query, transform, write));
		prepare(rule.effect(write, write.bindings()));
		when(objects.restrictedHistory(actor, "orders")).thenReturn(true);
		expectDenied();
		verify(objects).restrictedHistory(actor, "orders");
	}

	@Test
	void legacyAssistantCannotDecideAnAction() {
		var assistant = step("chat", "AGENT", "question", "");
		var write = step("write", "ACTION", "$step.chat", "");
		var rule = rule("TIME", Map.of(), Map.of(), List.of(assistant, write));
		prepare(rule.effect(write, write.bindings()));
		expectDenied();
	}

	@Test
	void ignoresUnrelatedBranchesAndEscapedText() {
		var query = step("unused", "FUNCTION", "$all.orders", "");
		var write = step("write", "ACTION", "$$step.unused", "");
		var rule = rule("TIME", Map.of(), Map.of(), List.of(query, write));
		prepare(rule.effect(write, write.bindings()));
		gate.requireApplicant(actor, request);
		verifyNoInteractions(objects);
	}

	@Test
	void onlyFollowsTheRequestedActionEvenWhenBindingsAreIdentical() {
		var query = step("sensitive", "FUNCTION", "$all.orders", "");
		var first = step("first", "ACTION", "constant", "sensitive");
		var next = step("next", "ACTION", "constant", "");
		var definition = rule("TIME", Map.of(), Map.of(), List.of(query, first, next));
		prepare(definition.approvalEffect("next"));
		gate.requireApplicant(actor, request);
		verifyNoInteractions(objects);
		prepare(definition.approvalEffect("first"));
		when(objects.restrictedHistory(actor, "orders")).thenReturn(true);
		expectDenied();
	}

	private void expectDenied() {
		assertThatThrownBy(() -> gate.requireApplicant(actor, request)).isInstanceOfSatisfying(BusinessException.class,
				ex -> assertThat(ex.code()).isEqualTo("AUTOMATION_HISTORY_DENIED"));
	}

	private void prepare(AutomationDefinitionDTO rule) {
		when(reviews.findAutomation(actor, "run", "action")).thenReturn(Optional.of(rule));
		when(access.authorizeWorker(actor, rule)).thenReturn(actor);
	}

	private AutomationStepDTO step(String key, String kind, String value, String condition) {
		return new AutomationStepDTO(key, key, kind, "action", 3, Map.of("value", value), false, "", List.of(),
				condition, "true", false);
	}

	private AutomationDefinitionDTO rule(String trigger, Map<String, String> inputs, Map<String, String> params,
			List<AutomationStepDTO> steps) {
		return new AutomationDefinitionDTO("创建", "", trigger, "source", "UPDATE", "EVERY", "", "ALWAYS", "", "function",
				2, inputs, false, "action", 3, params, "", null, 0, steps);
	}

}
