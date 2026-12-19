package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.dto.OntologyEditDTO;
import io.ontoaxis.object.dto.OntologyReadDTO;
import io.ontoaxis.object.repository.impl.JooqActionRunRepository;
import io.ontoaxis.object.security.CurrentObjectAuthorization;
import io.ontoaxis.object.service.ActionApprovalGate;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 本体场景的授权、命令幂等、审批边界与预览核验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class OntologySimulationServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "发起人");

	private final CurrentObjectAuthorization authorization = mock(CurrentObjectAuthorization.class);

	private final ActionApprovalGate approvals = mock(ActionApprovalGate.class);

	private final ActionTransactionService actions = mock(ActionTransactionService.class);

	private final ActionMutationService mutations = mock(ActionMutationService.class);

	private final JooqActionRunRepository runs = mock(JooqActionRunRepository.class);

	private final OntologyScenarioTransactionService scenarios = new OntologyScenarioTransactionService(actions,
			mutations, runs, mock());

	private final DefaultOntologySimulationService service = new DefaultOntologySimulationService(authorization,
			actions, approvals, scenarios);

	private final String action = UUID.randomUUID().toString();

	private final String source = UUID.randomUUID().toString();

	private final ActionRequestDTO request = new ActionRequestDTO(UUID.randomUUID().toString(), 2, source, 1, "", 0, "",
			0, Map.of("state", "ready"));

	private final ActionResultDTO expected = new ActionResultDTO(source, 2, "", Map.of(), request.values());

	private final List<OntologyEditDTO> edits = List.of(new OntologyEditDTO(action, request));

	/**
	 * 发布后撤销的权限必须在重放前生效。
	 */
	@Test
	void revoked() {
		doThrow(new BusinessException(403, "ACTION_DENIED", "已撤权")).when(authorization).requireActionExecution(actor);
		assertThatThrownBy(() -> service.simulate(actor, edits)).hasMessage("已撤权");
		assertThatThrownBy(() -> service.commit(actor, edits, List.of(expected))).hasMessage("已撤权");
		doThrow(new BusinessException(403, "OBJECT_READ_DENIED", "已撤权")).when(authorization).requireInstanceRead(actor);
		assertThatThrownBy(() -> service.read(actor, List.of(), "type", source, 0)).hasMessage("已撤权");
		verifyNoInteractions(actions, mutations, approvals, runs);
	}

	/**
	 * 原子批次不能直接写入需要审核的动作，也不能创建待审命令。
	 */
	@Test
	void reviewer() {
		when(actions.definition(actor, action, 2, true)).thenReturn(definition("reviewer"));
		assertThatThrownBy(() -> service.commit(actor, edits, List.of(expected))).isInstanceOf(BusinessException.class)
			.hasMessageContaining("单独提交审批");
		verifyNoInteractions(mutations, approvals, runs);
	}

	/**
	 * 重试只返回原成功命令的结果，不重复执行。
	 */
	@Test
	void successfulReplay() {
		when(actions.definition(actor, action, 2, true)).thenReturn(definition(""));
		var prior = new ActionRunDTO(request.requestId(), action, "就绪", 2, "SUCCEEDED", "", expected, null);
		when(runs.replay(actor, action, request)).thenReturn(Optional.of(prior));
		assertThat(service.commit(actor, edits, List.of(expected))).containsExactly(expected);
		verifyNoInteractions(mutations, approvals);
	}

	/**
	 * 跨模型读取的版本应在原读取时机检查。
	 */
	@Test
	void readVersions() {
		var actionDefinition = definition("");
		when(actions.definition(actor, action, 2, true)).thenReturn(actionDefinition);
		when(runs.insert(actor, action, request, "PENDING", "执行中")).thenReturn(true);
		when(mutations.apply(actor, actionDefinition, request, false)).thenReturn(expected);
		var reads = List.of(new OntologyReadDTO(0, "type", source, 1), new OntologyReadDTO(1, "type", "@1", 2));
		assertThat(service.commit(actor, edits, List.of(expected), reads)).containsExactly(expected);
		verify(mutations).read(actor, "type", source, 1, true);
		verify(mutations).read(actor, "type", source, 2, true);
	}

	/**
	 * 即使对象版本相同，也不能忽略预览值变化。
	 */
	@Test
	void unexpectedResult() {
		var actionDefinition = definition("");
		when(actions.definition(actor, action, 2, true)).thenReturn(actionDefinition);
		when(runs.insert(actor, action, request, "PENDING", "执行中")).thenReturn(true);
		var changed = new ActionResultDTO(source, 2, "", Map.of("state", "unexpected"), request.values());
		when(mutations.apply(actor, actionDefinition, request, false)).thenReturn(changed);
		assertThatThrownBy(() -> service.commit(actor, edits, List.of(expected))).hasMessageContaining("重新预览");
	}

	/**
	 * @param reviewer 指定的审批人或空串
	 * @return 仅修改状态的测试动作
	 */
	private ActionDefinitionDTO definition(String reviewer) {
		return new ActionDefinitionDTO("Ready", "就绪", "", "ACTIVE", "type", "EDIT", "", List.of("state"), List.of(),
				Map.of(), "", "", reviewer);
	}

}
