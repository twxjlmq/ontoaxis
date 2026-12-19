package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.ontoaxis.aip.dto.AgentDetailDTO;
import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.dto.AgentToolDTO;
import io.ontoaxis.aip.repository.impl.JooqAgentRepository;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 函数开启和跨模块调用均需复核身份、只读性和本次启用代次。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AgentFunctionServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "本人");

	private final JooqAgentRepository repository = mock(JooqAgentRepository.class);

	private final AgentAccess access = mock(AgentAccess.class);

	private final AgentService agents = mock(AgentService.class);

	private final AgentRunService runs = mock(AgentRunService.class);

	private final AgentFunctionService service = new AgentFunctionService(access, repository, agents, runs);

	private final AgentRunDTO input = new AgentRunDTO("request", "session", 3, null, "问题", List.of(), Map.of(), true,
			false, Map.of(), false);

	/** 未经授权的跨模块调用不能探测定义及状态。 */
	@Test
	void checksCurrentCallerBeforeLookup() {
		doThrow(new BusinessException(403, "DENIED", "拒绝")).when(access)
			.require(actor, "aip:agent:read", "aip:agent:execute", "system:llm-provider:execute");
		assertThatThrownBy(() -> service.invoke(actor, "a", input)).isInstanceOf(BusinessException.class)
			.hasMessage("拒绝");
		verifyNoInteractions(repository, agents, runs);
	}

	/** 动作、写状态和未知类型均不能作为只读函数开启或运行。 */
	@Test
	void prohibitsMutableTools() {
		when(repository.functionEpoch(actor, "a", 3)).thenReturn(1L);
		for (String kind : List.of("ACTION", "STATE", "UNRECOGNIZED")) {
			published(List.of(new AgentToolDTO(kind, "工具", "", "ref", 1L)));
			assertThatThrownBy(() -> service.configure(actor, "a", 3, true)).isInstanceOf(BusinessException.class)
				.hasMessageContaining("只读");
			assertThatThrownBy(() -> service.invoke(actor, "a", input)).isInstanceOf(BusinessException.class)
				.hasMessageContaining("只读");
		}
		verify(repository, never()).configureFunction(actor, "a", 3, true);
		verifyNoInteractions(runs);
	}

	/** 停用后立即重新开放，也不能让原调用继续发送请求。 */
	@Test
	void rejectsReactivatedVersion() {
		published(List.of());
		when(repository.functionEpoch(actor, "a", 3)).thenReturn(1L, 3L);
		when(runs.runAsFunction(eq(actor), eq("a"), eq(input), any())).thenAnswer(invocation -> {
			invocation.getArgument(3, Runnable.class).run();
			throw new AssertionError("旧请求应在下一轮外发前中止");
		});
		assertThatThrownBy(() -> service.invoke(actor, "a", input)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("启用状态");
	}

	/** 防止经由其他函数再次调用助手形成递归，异常后调用栈上的保护随作用域释放。 */
	@Test
	void blocksRecursionAndUnwinds() {
		published(List.of());
		when(repository.functionEpoch(actor, "a", 3)).thenReturn(1L);
		AgentAnswerDTO unsafe = new AgentAnswerDTO("request", "答复", List.of(), List.of(), List.of(), Map.of("隐藏", "值"),
				"", 0, Map.of());
		when(runs.runAsFunction(eq(actor), eq("a"), eq(input), any()))
			.thenAnswer(invocation -> service.invoke(actor, "a", input))
			.thenReturn(unsafe);
		assertThatThrownBy(() -> service.invoke(actor, "a", input)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("再次调用");
		assertThatThrownBy(() -> service.invoke(actor, "a", input)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("输出范围");
	}

	/** 模拟固定版本已经存在。 */
	private void published(List<AgentToolDTO> tools) {
		var definition = new AgentDefinitionDTO("助手", "", "", "指令", "", 0.0, "provider", 1L, "model", List.of(),
				List.of(), List.of(), tools);
		when(agents.detail(actor, "a", 3)).thenReturn(new AgentDetailDTO(null, definition));
	}

}
