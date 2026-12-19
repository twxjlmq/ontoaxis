package io.ontoaxis.aip.service.impl;

import java.util.List;
import io.ontoaxis.core.trace.ExecutionTracer;
import java.util.Map;

import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.AiLogicDetailDTO;
import io.ontoaxis.aip.dto.AiLogicResultDTO;
import io.ontoaxis.aip.dto.AiLogicSummaryDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * AI 函数执行确认、发布修订和撤回保护。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AiLogicRunServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "author", "本人");

	private final AiLogicService definitions = mock(AiLogicService.class);

	private final AiLogicExecutor executor = mock(AiLogicExecutor.class);

	private final AiLogicRunService service = new AiLogicRunService(mock(AgentAccess.class), definitions, executor,
			mock(AiLogicTraceService.class), mock(), new ExecutionTracer(List.of()));

	private final AiLogicDefinitionDTO draft = new AiLogicDefinitionDTO("订单", "", List.of("name"), List.of(), "name",
			"STRING");

	/** 正式执行不能附带工作稿或冒用试跑入口。 */
	@Test
	void rejectsAmbiguousInput() {
		assertThatThrownBy(() -> service.runLogicFunction(actor, "id", 1, draft, Map.of(), true))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.runLogicFunction(actor, "id", 0, null, Map.of(), true))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.runLogicFunction(actor, "id", 0, draft, Map.of(), false))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(executor, definitions);
	}

	/** 执行期间主资源删除后拒绝交付。 */
	@Test
	void blocksDeliveryAfterDelete() {
		var summary = new AiLogicSummaryDTO("id", "订单", "", 1, 1, "", true, null);
		when(definitions.published(actor, "id", 1)).thenReturn(new AiLogicDetailDTO(summary, draft))
			.thenThrow(new BusinessException(404, "AI_LOGIC_MISSING", "函数不可用"));
		when(executor.executeDefinition(eq(actor), eq(draft), any(), any(), any(), any())).thenAnswer(invocation -> {
			invocation.getArgument(3, Runnable.class).run();
			return new AiLogicResultDTO("错误结果", List.of(), "request");
		});
		assertThatThrownBy(() -> service.runLogicFunction(actor, "id", 1, null, Map.of("name", "订单"), true))
			.isInstanceOf(BusinessException.class);
	}

}
