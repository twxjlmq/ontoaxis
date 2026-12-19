package io.ontoaxis.aip.service.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.ontoaxis.aip.dto.ChatActionDTO;
import io.ontoaxis.aip.dto.ChatReferenceDTO;
import io.ontoaxis.aip.dto.ChatSummaryDTO;
import io.ontoaxis.aip.repository.impl.JooqChatConfirmationRepository;
import io.ontoaxis.aip.repository.impl.JooqChatRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.wiki.service.WikiService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 会话动作预检不可写入对象，确认只接受用户核对过的原命令和仍有效的知识依据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ChatActionServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "使用人");

	private final String action = UUID.randomUUID().toString();

	private final String request = UUID.randomUUID().toString();

	private final JooqChatRepository chats = mock(JooqChatRepository.class);

	private final JooqChatConfirmationRepository confirmations = mock(JooqChatConfirmationRepository.class);

	private final WikiService wiki = mock(WikiService.class);

	private final ActionExecutionService actions = mock(ActionExecutionService.class);

	private final ChatActionService service = new ChatActionService(chats, wiki, actions,
			new ChatConfirmationService(confirmations), mock(AgentRunStorageService.class));

	private final ChatSummaryDTO chat = new ChatSummaryDTO("mine", "会话", 2, null);

	private final ChatActionDTO proposal = proposal(2, Map.of("a", "1", "b", "2"));

	/**
	 * @param version 预期对象版本
	 * @param values 动作参数
	 * @return 含固定版本知识依据的建议
	 */
	private ChatActionDTO proposal(long version, Map<String, String> values) {
		return new ChatActionDTO(new ActionRequestDTO(request, 1, "object", version, "", 0, "", 0, values),
				List.of(new ChatReferenceDTO("wiki", 1)));
	}

	/** 预检不执行动作，确认后仍可能进入审批。 */
	@Test
	void bindsDigestToCommandAndPreservesApproval() {
		when(chats.loadChatSummary(actor, "mine")).thenReturn(chat);
		var preview = service.preview(actor, "mine", action, proposal);
		verify(actions, never()).execute(actor, action, proposal.request());
		var digest = ArgumentCaptor.forClass(String.class);
		verify(confirmations).issue(eq(actor), eq(chat), eq(action), eq(proposal), digest.capture());
		assertThat(digest.getValue()).hasSize(64).isNotEqualTo(preview.token());
		assertThat(preview.toString()).doesNotContain(preview.token());
		var reordered = new LinkedHashMap<String, String>();
		reordered.put("b", "2");
		reordered.put("a", "1");
		var pending = new ActionRunDTO(request, action, "更新", 1, "PENDING", "待审", null, null);
		when(actions.execute(actor, action, proposal.request())).thenReturn(pending);
		assertThat(service.confirm(actor, "mine", action, proposal(2, reordered), preview.token(), true))
			.isSameAs(pending);
		verify(confirmations).accept(actor, "mine", action, request, digest.getValue());
		verify(wiki, times(2)).citation(actor, "wiki", 1);
	}

	/** 版本、值、凭证和原引用均参与摘要，不能只凭请求标识提交。 */
	@Test
	void bindsVersionsValuesTokenAndEvidence() {
		var signer = new ChatConfirmationService(confirmations);
		signer.accept(actor, "mine", action, proposal, "token");
		signer.accept(actor, "mine", action, proposal(3, proposal.request().values()), "token");
		signer.accept(actor, "mine", action, proposal(2, Map.of("a", "2", "b", "2")), "token");
		signer.accept(actor, "mine", action, proposal, "another");
		signer.accept(actor, "mine", action, new ChatActionDTO(proposal.request(), List.of()), "token");
		var digest = ArgumentCaptor.forClass(String.class);
		verify(confirmations, times(5)).accept(eq(actor), eq("mine"), eq(action), eq(request), digest.capture());
		assertThat(digest.getAllValues()).doesNotHaveDuplicates();
	}

	/** 确认必须明确且凭证有效。 */
	@Test
	void rejectsMissingOrStaleConfirmation() {
		assertThatThrownBy(() -> service.confirm(actor, "mine", action, proposal, "token", false))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(chats, confirmations, actions);
		doThrow(new BusinessException(409, "CHAT_CONFIRMATION_CONFLICT", "过期")).when(confirmations)
			.accept(eq(actor), eq("mine"), eq(action), eq(request), anyString());
		assertThatThrownBy(() -> service.confirm(actor, "mine", action, proposal, "token", true))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(actions);
	}

	/** 非本人会话和已撤权依据都要在提交前拦截。 */
	@Test
	void blocksForeignChatAndStaleEvidence() {
		when(chats.loadChatSummary(actor, "other")).thenThrow(new BusinessException(404, "CHAT_MISSING", "不可见"));
		assertThatThrownBy(() -> service.preview(actor, "other", action, proposal))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(wiki);
		when(wiki.citation(actor, "wiki", 1)).thenThrow(new BusinessException(409, "WIKI_STALE", "已失效"));
		assertThatThrownBy(() -> service.confirm(actor, "mine", action, proposal, "token", true))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(confirmations, actions);
	}

}
