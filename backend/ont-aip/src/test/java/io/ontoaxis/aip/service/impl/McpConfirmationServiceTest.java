package io.ontoaxis.aip.service.impl;

import java.util.Map;
import java.util.Optional;

import io.ontoaxis.aip.dto.McpConfirmationDTO;
import io.ontoaxis.aip.dto.McpConfirmationStatusDTO;
import io.ontoaxis.aip.repository.impl.JooqMcpConfirmationRepository;
import io.ontoaxis.mcp.service.McpPersonalAccess;
import io.ontoaxis.aip.integration.mcp.ActionTools;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.service.ActionExecutionService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * MCP 请求、交互确认与后续审批是三个独立步骤，只有确认才触发动作提交。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class McpConfirmationServiceTest {

	private final JooqMcpConfirmationRepository store = mock(JooqMcpConfirmationRepository.class);

	private final McpPersonalAccess access = mock(McpPersonalAccess.class);

	private final ActionExecutionService actions = mock(ActionExecutionService.class);

	private final McpConfirmationService service = new McpConfirmationService(store, actions, access);

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "alice", "Alice");

	private final McpPersonalAccess.Token token = new McpPersonalAccess.Token("personal", 1);

	private final ActionRequestDTO input = new ActionRequestDTO("client", 2, "obj", 3, "", 0, "", 0,
			Map.of("name", "A"));

	private final ActionRequestDTO saved = new ActionRequestDTO("server", 2, "obj", 3, "", 0, "", 0,
			Map.of("name", "A"));

	private final McpConfirmationDTO info = new McpConfirmationDTO("server", "action", "更新", 2, "EDIT", true,
			"personal", null, null);

	@Test
	void externalRequestOnlyPreviewsAndQueues() {
		var definition = mock(ActionDefinitionDTO.class);
		when(access.current(actor, ActionTools.EXECUTE)).thenReturn(token);
		when(actions.requireDefinition(actor, "action", 2)).thenReturn(definition);
		when(store.issue(actor, token, "action", input, definition))
			.thenReturn(Optional.of(new McpConfirmationStatusDTO("server", "WAITING_CONFIRMATION")));
		assertThat(service.request(actor, "action", input).status()).isEqualTo("WAITING_CONFIRMATION");
		var order = inOrder(access, actions, store);
		order.verify(access).current(actor, ActionTools.EXECUTE);
		order.verify(actions).requireDefinition(actor, "action", 2);
		order.verify(actions).preview(actor, "action", input);
		order.verify(store).issue(actor, token, "action", input, definition);
		verifyNoMoreInteractions(actions);
	}

	@Test
	void revokedTokenCannotConsumeOrSubmit() {
		when(store.pending(actor, "server", true))
			.thenReturn(new JooqMcpConfirmationRepository.Pending(info, token, saved));
		doThrow(new BusinessException(409, "MCP_TOKEN_INVALID", "原令牌已失效")).when(access)
			.recheck(actor, token, ActionTools.EXECUTE);
		assertThatThrownBy(() -> service.confirm(actor, "server")).isInstanceOf(BusinessException.class);
		verify(store, never()).decide(actor, "server", true);
		verifyNoInteractions(actions);
	}

	@Test
	void confirmationSubmitsStoredCommandForApproval() {
		when(store.pending(actor, "server", true))
			.thenReturn(new JooqMcpConfirmationRepository.Pending(info, token, saved));
		when(actions.submitAutomated(actor, "action", saved))
			.thenReturn(new ActionRunDTO("server", "action", "更新", 2, "PENDING", "等待审批", null, null));
		assertThat(service.confirm(actor, "server").status()).isEqualTo("PENDING");
		var order = inOrder(access, actions, store);
		order.verify(store).pending(actor, "server", true);
		order.verify(access).recheck(actor, token, ActionTools.EXECUTE);
		order.verify(store).decide(actor, "server", true);
		order.verify(actions).submitAutomated(actor, "action", saved);
		verifyNoMoreInteractions(actions);
	}

	@Test
	void retryReadsCurrentApprovalStatusWithoutResubmitting() {
		when(access.current(actor, ActionTools.EXECUTE)).thenReturn(token);
		when(store.replay(actor, token, "action", input))
			.thenReturn(Optional.of(new McpConfirmationStatusDTO("server", "SUBMITTED")));
		when(actions.approvalStatus(actor, "action", 2, "server")).thenReturn("SUCCEEDED");
		assertThat(service.request(actor, "action", input).status()).isEqualTo("SUCCEEDED");
		verify(actions).approvalStatus(actor, "action", 2, "server");
		verifyNoMoreInteractions(actions);
	}

	@Test
	void rejectCanNeverRunAction() {
		assertThat(service.reject(actor, "server").status()).isEqualTo("REJECTED");
		verify(store).decide(actor, "server", false);
		verifyNoInteractions(actions);
	}

}
