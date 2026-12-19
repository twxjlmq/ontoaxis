package io.ontoaxis.workshop.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.repository.impl.JooqWorkshopAppRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 应用血缘按读取授权筛选且仅投递直接引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WorkshopLineageProviderTest {

	/** 检查根节点授权和上游同一资源的可见性。 */
	@Test
	void exposesOnlyPermittedInputs() {
		var repository = mock(JooqWorkshopAppRepository.class);
		var provider = new WorkshopLineageProvider(repository);
		assertThat(provider.nodes(new AuthenticatedIdentity("issuer", "owner", "负责人"), Set.of(), 5)).isEmpty();
		verifyNoInteractions(repository);
		var variable = new WorkshopVariableDTO("set", "订单", "OBJECT_SET", "type", "");
		var action = new WorkshopWidgetDTO("write", "变更", "ACTION", "set", List.of(), "", "act", 3, Map.of());
		var function = new WorkshopWidgetDTO("view", "统计", "FUNCTION", "set", List.of(), "", "fn", 2, Map.of());
		var section = new WorkshopSectionDTO("section", "分区", 2, List.of(action, function));
		var value = new WorkshopDefinitionDTO("看板", "", List.of(variable),
				List.of(new WorkshopPageDTO("page", "主页", List.of(section))));
		assertThat(provider.inputs(value, Set.of("logic:function:read")))
			.containsExactly(new LineageInputDTO("FUNCTION", "fn", 2, "组件 · 统计 [view]"));
		assertThat(provider.inputs(value,
				Set.of("object:type:read", "object:instance:read", "object:link:read", "object:action:read")))
			.containsExactly(new LineageInputDTO("OBJECT", "type", 0, "变量 · 订单 [set]"),
					new LineageInputDTO("ACTION", "act", 3, "组件 · 变更 [write]"),
					new LineageInputDTO("OBJECT", "type", 0, "组件 · 变更 [write]"),
					new LineageInputDTO("OBJECT", "type", 0, "组件 · 统计 [view]"));
	}

	/** 助手与函数按组件定位。静态字符串不可伪造字段引用。 */
	@Test
	void identifiesWidgetSourcesAndAgentOutputs() {
		var provider = new WorkshopLineageProvider(mock(JooqWorkshopAppRepository.class));
		var set = new WorkshopVariableDTO("set", "订单", "OBJECT_SET", "type", "");
		var agent = new WorkshopWidgetDTO("ask", "问答", "AGENT", "", List.of(), "", "a", 3,
				Map.of("orders", "$output.set"));
		var function = new WorkshopWidgetDTO("view", "统计", "FUNCTION", "set", List.of("amount"), "", "fn", 2,
				Map.of("client", "$field.client", "x", "$$field.x"));
		var section = new WorkshopSectionDTO("section", "分区", 2, List.of(agent, function));
		var value = new WorkshopDefinitionDTO("看板", "", List.of(set),
				List.of(new WorkshopPageDTO("page", "主页", List.of(section))));
		assertThat(provider.inputs(value, Set.of("aip:agent:read")))
			.containsExactly(new LineageInputDTO("AGENT", "a", 3, "组件 · 问答 [ask]"));
		assertThat(provider.inputs(value, Set.of("object:type:read", "object:instance:read"))).containsExactly(
				new LineageInputDTO("OBJECT", "type", 0, "变量 · 订单 [set]"),
				new LineageInputDTO("OBJECT", "type", 0, "组件 · 问答 [ask]"),
				new LineageInputDTO("OBJECT", "type", 0, "组件 · 统计 [view]", List.of("amount", "client")));
	}

	/** 即使名称、上游类型和字段完全一致，也保留两个页面的各自引用。 */
	@Test
	void distinguishesSameNamedWidgetsAndVariablesAcrossPages() {
		var provider = new WorkshopLineageProvider(mock(JooqWorkshopAppRepository.class));
		var open = new WorkshopVariableDTO("open", "订单", "OBJECT_SET", "type", "");
		var closed = new WorkshopVariableDTO("closed", "订单", "OBJECT_SET", "type", "");
		var first = new WorkshopWidgetDTO("first", "列表", "TABLE", "open", List.of("amount"), "", "", 0, Map.of());
		var second = new WorkshopWidgetDTO("second", "列表", "TABLE", "closed", List.of("amount"), "", "", 0, Map.of());
		var pageA = new WorkshopPageDTO("a", "待处理", List.of(new WorkshopSectionDTO("sa", "分区", 1, List.of(first))));
		var pageB = new WorkshopPageDTO("b", "已处理", List.of(new WorkshopSectionDTO("sb", "分区", 1, List.of(second))));
		var app = new WorkshopDefinitionDTO("看板", "", List.of(open, closed), List.of(pageA, pageB));
		assertThat(provider.inputs(app, Set.of("object:type:read", "object:instance:read")))
			.extracting(LineageInputDTO::label)
			.containsExactly("变量 · 订单 [open]", "变量 · 订单 [closed]", "组件 · 列表 [first]", "组件 · 列表 [second]");
	}

}
