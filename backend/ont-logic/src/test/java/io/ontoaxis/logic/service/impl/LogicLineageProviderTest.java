package io.ontoaxis.logic.service.impl;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicArgumentDTO;
import io.ontoaxis.logic.dto.LogicBlockDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.repository.impl.JooqLogicCatalogRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 函数血缘按读取授权筛选且仅投递直接引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class LogicLineageProviderTest {

	/** 检查根节点授权和上游同一资源的可见性。 */
	@Test
	void exposesOnlyPermittedInputs() {
		var repository = mock(JooqLogicCatalogRepository.class);
		var provider = new LogicLineageProvider(repository);
		assertThat(provider.nodes(new AuthenticatedIdentity("issuer", "owner", "负责人"), Set.of(), 5)).isEmpty();
		verifyNoInteractions(repository);
		var input = new LogicInputDTO("orders", "OBJECT_SET", "内部描述", "type");
		var value = new LogicDefinitionDTO("count", "订单数", "", List.of(input, input), List.of(), "INTEGER", List.of());
		assertThat(provider.inputs(value, Set.of("object:type:read"))).isEmpty();
		assertThat(provider.inputs(value, Set.of("object:type:read", "object:instance:read")))
			.containsExactly(new LineageInputDTO("OBJECT", "type", 0, "集合参数"));
	}

	/** 聚合函数只标出真实的维度与度量。 */
	@Test
	void identifiesAggregationDimensionsAndMeasure() {
		var provider = new LogicLineageProvider(mock(JooqLogicCatalogRepository.class));
		var input = new LogicInputDTO("orders", "OBJECT_SET", "", "type");
		var block = new LogicBlockDTO("sales", "SET_AGGREGATE_2D",
				List.of(new LogicArgumentDTO("REF", "orders"), new LogicArgumentDTO("STRING", "category"),
						new LogicArgumentDTO("STRING", "SUM"), new LogicArgumentDTO("STRING", "amount")));
		var definition = new LogicDefinitionDTO("amount", "销售", "", List.of(input), List.of(block), "AGGREGATION_2D",
				List.of());
		assertThat(provider.inputs(definition, Set.of("object:type:read", "object:instance:read")))
			.containsExactly(new LineageInputDTO("OBJECT", "type", 0, "集合参数", List.of("category", "amount")));
	}

}
