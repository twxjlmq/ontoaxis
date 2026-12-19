package io.ontoaxis.app;

import java.util.List;
import java.util.Map;
import java.util.Set;
import io.ontoaxis.app.integration.WorkflowLineage;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.LineageEventDTO;
import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 潜在触发与直接引用严格分离。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WorkflowLineageTest {

	@Test
	void eventAndFieldScope() {
		var type = new LineageNodeDTO("OBJECT", "order", "订单", 1, "ACTIVE", List.of(), null, List.of("amount"));
		var action = new LineageNodeDTO("ACTION", "edit", "修改", 1, "ACTIVE", List.of())
			.withEvent(new LineageEventDTO("order", "UPDATE", ""));
		var rule = new LineageNodeDTO("AUTOMATION", "alarm", "告警", 1, "ACTIVE",
				List.of(new LineageInputDTO("OBJECT", "order", 0, "对象触发")));
		var grant = new EffectiveAuthorizationDTO(new AuthenticatedIdentity("issuer", "user", "name"), Set.of(),
				Set.of(), Map.of(), Map.of());
		var graph = new WorkflowLineage(List
			.of((a, p, l) -> List.of(type, action, rule.withEvent(new LineageEventDTO("order", "CREATE", "amount")))),
				10);
		assertThat(graph.graph(grant).nodes().getLast().potentialTriggers()).isEmpty();
		for (String field : List.of("amount", "hidden")) {
			var order = rule.withEvent(new LineageEventDTO("order", "ANY", field));
			var result = new WorkflowLineage(List.of((a, p, l) -> List.of(type, action, order)), 10).graph(grant)
				.nodes()
				.getLast();
			assertThat(result.inputs()).hasSize(1);
			assertThat(result.potentialTriggers()).hasSize(field.equals("amount") ? 1 : 0);
		}
	}

}
