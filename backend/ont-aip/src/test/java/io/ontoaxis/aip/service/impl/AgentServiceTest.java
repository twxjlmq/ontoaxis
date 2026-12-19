package io.ontoaxis.aip.service.impl;

import java.util.List;

import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.ontoaxis.aip.dto.AgentDetailDTO;
import io.ontoaxis.aip.dto.AgentSummaryDTO;
import io.ontoaxis.aip.dto.AgentToolDTO;
import io.ontoaxis.aip.dto.AgentVariableDTO;
import io.ontoaxis.aip.dto.ChatReferenceDTO;
import io.ontoaxis.aip.repository.impl.JooqAgentRepository;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.dto.ObjectSetSummaryDTO;
import io.ontoaxis.object.service.LinkTypeReader;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.service.SavedObjectSetReader;
import io.ontoaxis.wiki.service.WikiService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 助手发布时的动态授权、引用绑定和版本冻结。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AgentServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "负责人");

	private final JooqAgentRepository repository = mock(JooqAgentRepository.class);

	private final TextModelGateway gateway = mock(TextModelGateway.class);

	private final WikiService wiki = mock(WikiService.class);

	private final SavedObjectSetReader sets = mock(SavedObjectSetReader.class);

	private final AgentAccess access = mock(AgentAccess.class);

	private final AgentToolService tools = mock(AgentToolService.class);

	private final AgentService service = new AgentService(repository, access, gateway, wiki, sets, tools,
			mock(ObjectEventFeed.class), mock(LinkTypeReader.class), List.of());

	/** 集合固定当前类型和版本，发布前先鉴权再加锁；重复引用仅锁一次。 */
	@Test
	void verifiesReferencesBeforePublication() {
		var first = new AgentVariableDTO("订单", "", "OBJECT_SET", "", true, "type", "set", 2L);
		var second = new AgentVariableDTO("历史订单", "", "OBJECT_SET", "", false, "type", "set", 2L);
		var value = definition(List.of(first, second), List.of());
		var summary = new AgentSummaryDTO("a", "助手", "", "", 3, 0, true, "", null);
		when(repository.detail(actor, "a", 0, false)).thenReturn(new AgentDetailDTO(summary, value));
		var set = new ObjectSetSummaryDTO("set", "type", "订单", "", "DYNAMIC", 2, null);
		when(sets.detail(actor, "set", 2)).thenReturn(new SavedObjectSetDTO(set, null, List.of()));
		service.publish(actor, "a", 3);
		verify(gateway).open("provider", 0, "model", "指令");
		verify(wiki).citation(actor, "article", 1);
		var order = inOrder(access, sets, repository);
		order.verify(access).require(actor, "object:type:read", "object:instance:read", "object:set:read");
		order.verify(sets).reserve(actor, "set");
		order.verify(sets, org.mockito.Mockito.times(2)).detail(actor, "set", 2);
		order.verify(repository).publish(actor, "a", 3);
	}

	/** 模型版本失效不发布，调用模型仅限正式运行及试聊接口。 */
	@Test
	void rejectsInvalidModelBeforeReadingContext() {
		var failure = new BusinessException(409, "MODEL_CHANGED", "版本已变化");
		when(gateway.open("provider", 0, "model", "指令")).thenThrow(failure);
		assertThatThrownBy(() -> service.validate(actor, definition(List.of(), List.of()))).isSameAs(failure);
		verifyNoInteractions(sets, wiki, repository);
	}

	/**
	 * 同名变量不代表可以跨对象类型回写。隐藏集合也不能被当作检索上下文。
	 */
	@Test
	void rejectsCrossTypeAndHiddenSources() {
		var target = new AgentVariableDTO("目标", "", "OBJECT_SET", "", true, "type", "set", 2L, "来源", "来源");
		for (var source : List.of(new AgentVariableDTO("来源", "", "OBJECT_SET", "", true, "other", "set", 2L),
				new AgentVariableDTO("来源", "", "OBJECT_SET", "", false, "type", "set", 2L))) {
			assertThatThrownBy(() -> service.validate(actor, definition(List.of(target, source), List.of())))
				.isInstanceOf(BusinessException.class)
				.hasMessageContaining("回写来源");
		}
		verifyNoInteractions(sets);
	}

	/**
	 * 原集合占满表达式容量时，应在配置校验阶段提示，避免到模型调用完成后才失败。
	 */
	@Test
	void reservesTwoStepsForSelection() {
		var target = new AgentVariableDTO("订单", "", "OBJECT_SET", "", true, "type", "set", 2L, "", "订单");
		var summary = new ObjectSetSummaryDTO("set", "type", "订单", "", "DYNAMIC", 2, null);
		var steps = new java.util.ArrayList<ObjectSetStepDTO>();
		for (int i = 0; i < 16; i++) {
			steps.add(new ObjectSetStepDTO(ObjectSetOperator.MATCH, "", List.of(), null));
			if (i > 0)
				steps.add(new ObjectSetStepDTO(ObjectSetOperator.UNION, "", List.of(), null));
		}
		var query = new ObjectQueryDTO("", List.of(), "", false, 1, 20, steps, "");
		when(sets.detail(actor, "set", 2)).thenReturn(new SavedObjectSetDTO(summary, query, List.of()));
		assertThatThrownBy(() -> service.validate(actor, definition(List.of(target), List.of())))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("29 步");
	}

	/** 空集合引用不能扩展成全部对象。 */
	@Test
	void rejectsMissingSetAndUnversionedFunction() {
		var variable = new AgentVariableDTO("订单", "", "OBJECT_SET", "", true, "type", "", 0L);
		var tool = new AgentToolDTO("FUNCTION", "查找", "", "f", 0L);
		assertThatThrownBy(() -> service.validate(actor, definition(List.of(variable), List.of())))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.validate(actor, definition(List.of(), List.of(tool))))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(sets, repository);
	}

	/** 同名集合不能把甲类型的空过滤条件传给乙类型的函数。 */
	@Test
	void rejectsCrossTypeScope() {
		var variable = new AgentVariableDTO("orders", "", "OBJECT_SET", "", true, "A", "set", 1L);
		var tool = new AgentToolDTO("CONTEXT_FUNCTION", "count", "", "fn", 1L);
		when(tools.inputs(actor, tool)).thenReturn(List.of(new LogicInputDTO("orders", "OBJECT_SET", "", "B")));
		assertThatThrownBy(() -> service.validate(actor, definition(List.of(variable), List.of(tool))))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(sets, repository, gateway);
	}

	/** 同名和大小写不同的重复工具拒绝保存。 */
	@Test
	void rejectsDuplicateToolNames() {
		var a = new AgentToolDTO("CLARIFY", "Find", "", "", 0L);
		var b = new AgentToolDTO("CLARIFY", "find", "", "", 0L);
		var variable = new AgentVariableDTO("find", "", "STRING", "", false, "", "", 0L);
		assertThatThrownBy(() -> service.save(actor, null, 0, definition(List.of(variable), List.of(a)), ""))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.save(actor, null, 0, definition(List.of(), List.of(a, b)), ""))
			.isInstanceOf(BusinessException.class);
		verifyNoInteractions(gateway, repository);
	}

	/**
	 * @param variables 测试变量
	 * @param tools 测试工具
	 * @return 绑定一个固定知识版本的助手
	 */
	private AgentDefinitionDTO definition(List<AgentVariableDTO> variables, List<AgentToolDTO> tools) {
		return new AgentDefinitionDTO("助手", "", "", "指令", "", 0.0, "provider", 0L, "model", List.of(),
				List.of(new ChatReferenceDTO("article", 1)), variables, tools);
	}

}
