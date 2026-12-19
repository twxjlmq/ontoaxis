package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import io.ontoaxis.aip.dto.ChatAskDTO;
import io.ontoaxis.aip.dto.ChatReferenceDTO;
import io.ontoaxis.aip.dto.ChatSummaryDTO;
import io.ontoaxis.aip.dto.ChatTurnDTO;
import io.ontoaxis.aip.repository.impl.JooqChatRepository;
import io.ontoaxis.aip.security.ChatAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.ontoaxis.wiki.dto.WikiSummaryDTO;
import io.ontoaxis.wiki.service.WikiService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 模型外发边界、调用失败补偿和历史回放。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ChatServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "使用人");

	private final JooqChatRepository repository = mock(JooqChatRepository.class);

	private final ChatStorageService storage = mock(ChatStorageService.class);

	private final WikiService wiki = mock(WikiService.class);

	private final TextModelGateway gateway = mock(TextModelGateway.class);

	private final ChatAccess access = mock(ChatAccess.class);

	private final ChatService service = new ChatService(repository, storage, wiki, gateway, access);

	private final UUID token = UUID.randomUUID();

	private final ChatReferenceDTO reference = new ChatReferenceDTO("order", 1);

	private final ChatSummaryDTO summary = new ChatSummaryDTO("chat", "会话", 2, null);

	/** 不允许将关键词自动检索的结果一并提交给模型。 */
	@Test
	void rejectsUnconfirmedAndImplicitEvidence() {
		var unconfirmed = new ChatAskDTO(1, "延期", "", List.of(reference), "provider", 1, "model", false);
		var implicit = new ChatAskDTO(1, "延期", "搜索", List.of(), "provider", 1, "model", true);
		assertThatThrownBy(() -> service.ask(actor, "chat", unconfirmed)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.ask(actor, "chat", implicit)).isInstanceOf(BusinessException.class);
		verifyNoInteractions(storage, repository, wiki, gateway);
	}

	/** 新注册模型版本可为零，历史及来源备注不发送。 */
	@Test
	void transmitsOnlyExplicitContext() {
		var input = new ChatAskDTO(1, "延期", "", List.of(reference), "provider", 0, "model", true);
		var definition = new WikiDefinitionDTO("术语", "业务", "TERM",
				"【PDF 原件 00000000-0000-0000-0000-000000000001】\n" + "超过期限", List.of(), "内部使用", "内部来源", "", "",
				List.of());
		var entry = new WikiDetailDTO(new WikiSummaryDTO("order", "术语", "业务", "TERM", "PUBLISHED", 3, 1, "", null),
				definition);
		when(storage.reserve(actor, "chat", 1)).thenReturn(token);
		when(wiki.citation(actor, "order", 1)).thenReturn(entry);
		var sent = new AtomicReference<Map<String, String>>();
		when(gateway.open(eq("provider"), eq(0L), eq("model"), anyString())).thenReturn(row -> {
			sent.set(row);
			return "答复";
		});
		when(repository.loadChatSummary(actor, "chat")).thenReturn(summary);
		service.ask(actor, "chat", input);
		assertThat(sent.get()).containsExactlyInAnyOrderEntriesOf(Map.of("问题", "延期", "知识摘录1", "术语\n超过期限"));
		verify(storage).finish(actor, "chat", token, input, "答复", List.of(reference));
	}

	/** 调用失败只释放本轮凭据，不自动重发。 */
	@Test
	void cancelsOnlyOwnReservation() {
		var input = new ChatAskDTO(1, "延期", "", List.of(), "provider", 1, "model", true);
		when(storage.reserve(actor, "chat", 1)).thenReturn(token);
		when(gateway.open(eq("provider"), eq(1L), eq("model"), anyString()))
			.thenThrow(new BusinessException(502, "FAIL", "错误"));
		assertThatThrownBy(() -> service.ask(actor, "chat", input)).isInstanceOf(BusinessException.class);
		verify(storage).cancel(actor, "chat", token);
		verifyNoInteractions(wiki, repository);
	}

	/** 权限撤销、引用失效后不返回原问题或模型答复。 */
	@Test
	void hidesRevokedMessages() {
		var turn = new ChatTurnDTO("message", "订单问题", "模型答复", "model", List.of(reference), null);
		when(repository.loadChatSummary(actor, "chat")).thenReturn(summary);
		when(repository.turns(actor, summary)).thenReturn(List.of(turn));
		when(access.canReplay(actor, true, true)).thenReturn(false, true);
		when(wiki.citation(actor, "order", 1)).thenThrow(new BusinessException(404, "WIKI_MISSING", "已失效"));
		for (int i = 0; i < 2; i++) {
			var message = service.detail(actor, "chat").messages().getFirst();
			assertThat(message.status()).isEqualTo("UNAVAILABLE");
			assertThat(message.question()).isEmpty();
			assertThat(message.answer()).doesNotContain("模型答复");
			assertThat(message.citations()).isEmpty();
		}
	}

}
