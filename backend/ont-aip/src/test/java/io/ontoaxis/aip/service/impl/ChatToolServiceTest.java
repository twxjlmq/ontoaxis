package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.aip.repository.impl.JooqChatRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 检查会话授权先于工具调用、固定函数版本、查询范围和结果上限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ChatToolServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "使用人");

	private final JooqChatRepository chats = mock(JooqChatRepository.class);

	private final ObjectInstanceReader objects = mock(ObjectInstanceReader.class);

	private final LinkInstanceReader links = mock(LinkInstanceReader.class);

	private final FunctionRegistry functions = mock(FunctionRegistry.class);

	private final ChatToolService service = new ChatToolService(chats, objects, links, functions);

	private final ObjectQueryDTO query = new ObjectQueryDTO("订单", List.of(), "", false, 1, 10);

	/** 其他人会话不得借用当前用户的工具权限。 */
	@Test
	void blocksBeforeReadingResources() {
		when(chats.loadChatSummary(actor, "other")).thenThrow(new BusinessException(404, "CHAT_MISSING", "会话不可见"));
		assertThatThrownBy(() -> service.objects(actor, "other", "type", query)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.links(actor, "other", "link", "", 1, 10))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.function(actor, "other", "fn", 1, Map.of(), Map.of()))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(objects, links, functions);
	}

	/** 固定调用来源，集合查询与标量分别按原签名提交。 */
	@Test
	void preservesVisibleScopeAndVersion() {
		service.objects(actor, "mine", "type", query);
		service.links(actor, "mine", "link", "endpoint", 1, 20);
		service.function(actor, "mine", "fn", 3, Map.of("threshold", "10"), Map.of("orders", query));
		verify(objects).query(actor, "type", query);
		verify(links).instances(actor, "link", "endpoint", false, false, 1, 20);
		verify(functions).execute(actor, "fn", 3, Map.of("threshold", "10"), LogicCaller.AIP, Map.of("orders", query));
	}

	/** 对象与关联明细受限，标量和集合不能声明同一参数。 */
	@Test
	void rejectsExcessAndAmbiguousInputs() {
		var oversized = new ObjectQueryDTO("", List.of(), "", false, 1, 21);
		assertThatThrownBy(() -> service.objects(actor, "mine", "type", oversized))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.links(actor, "mine", "link", "", 1, 21)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(
				() -> service.function(actor, "mine", "fn", 1, Map.of("orders", ""), Map.of("orders", query)))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(objects, links, functions);
	}

}
