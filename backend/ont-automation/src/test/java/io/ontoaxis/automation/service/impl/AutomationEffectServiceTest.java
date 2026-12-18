package io.ontoaxis.automation.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.repository.impl.JooqActionReviewRepository;
import io.ontoaxis.automation.security.AutomationExecutionAccess;
import io.ontoaxis.basic.service.NotificationService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import io.ontoaxis.core.service.DatasetPublicationReader;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.ObjectEventFeed;
import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final AuthorizationDataProvider provider = mock(AuthorizationDataProvider.class);

	private final RoleAdmissionLookup roles = mock(RoleAdmissionLookup.class);

	private final IdentityPlatformDirectory directory = mock(IdentityPlatformDirectory.class);

	private final FunctionRegistry functions = mock(FunctionRegistry.class);

	private final ActionExecutionService actions = mock(ActionExecutionService.class);

	private final NotificationService notifications = mock(NotificationService.class);

	private final AutomationEffectService effects = new AutomationEffectService(
			new AutomationExecutionAccess(mock(AuthorizationService.class), provider, roles, directory), functions,
			actions, notifications);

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
		verify(functions).validateInputs(actor, "function", 2, rule.inputs().keySet(), Map.of("text", "$id"));
		when(functions.execute(actor, "function", 2,
				Map.of("amount", "8", "id", "order", "version", "9", "text", "$id"), LogicCaller.AUTOMATION))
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
