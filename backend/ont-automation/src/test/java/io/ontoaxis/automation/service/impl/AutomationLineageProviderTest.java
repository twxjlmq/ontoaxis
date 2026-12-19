package io.ontoaxis.automation.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationStepDTO;
import io.ontoaxis.automation.repository.impl.JooqAutomationCatalogRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 自动化血缘按读取授权筛选且仅投递直接引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AutomationLineageProviderTest {

	/** 检查根节点授权和上游同一资源的可见性。 */
	@Test
	void exposesOnlyPermittedInputs() {
		var repository = mock(JooqAutomationCatalogRepository.class);
		var provider = new AutomationLineageProvider(repository);
		assertThat(provider.nodes(new AuthenticatedIdentity("issuer", "owner", "负责人"), Set.of(), 5)).isEmpty();
		verifyNoInteractions(repository);
		var step = new AutomationStepDTO("step", "运算", "FUNCTION", "fn", 2,
				Map.of("orders", "$all.9f416332-ab67-4310-b322-9a5e12ca12d8", "text", "$$all.literal"), false, "",
				List.of(), "", "", false);
		var value = new AutomationDefinitionDTO("规则", "", "DATASET", "source", "", "", "", "", "", "", 0, Map.of(),
				false, "", 0, Map.of(), "", null, 0, List.of(step));
		assertThat(provider.inputs(value, Set.of("dataset:definition:read")))
			.containsExactly(new LineageInputDTO("DATASET", "source", 0, "数据集触发"));
		assertThat(provider.inputs(value, Set.of("logic:function:read", "object:type:read", "object:instance:read")))
			.containsExactly(new LineageInputDTO("FUNCTION", "fn", 2, "调用函数"),
					new LineageInputDTO("OBJECT", "9f416332-ab67-4310-b322-9a5e12ca12d8", 0, "函数集合参数"));
	}

	/** 条件和有效字段绑定按资源汇总，助手版本需要独立授权。 */
	@Test
	void includesAgentAndExactTriggerFields() {
		var provider = new AutomationLineageProvider(mock(JooqAutomationCatalogRepository.class));
		var agent = new AutomationStepDTO("triage", "助手", "AGENT", "agent", 5,
				Map.of("q", "$field.client", "text", "$$field.literal"), false, "", List.of(), "", "", true);
		var rule = new AutomationDefinitionDTO("规则", "", "OBJECT", "orders", "", "", "status", "EQ", "待处理", "", 0,
				Map.of(), false, "", 0, Map.of(), "", null, 0, List.of(agent));
		assertThat(provider.inputs(rule, Set.of("object:type:read", "object:instance:read")))
			.containsExactly(new LineageInputDTO("OBJECT", "orders", 0, "对象触发", List.of("status", "client")));
		assertThat(provider.inputs(rule, Set.of("aip:agent:read")))
			.containsExactly(new LineageInputDTO("AGENT", "agent", 5, "调用助手"));
	}

}
