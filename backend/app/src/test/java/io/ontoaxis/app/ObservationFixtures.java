package io.ontoaxis.app;

import java.util.Set;
import java.util.Map;

import io.ontoaxis.aip.dto.ObservationQueryDTO;
import io.ontoaxis.aip.service.impl.ObservabilityService;
import io.ontoaxis.aip.dto.ExecutionFilterDTO;
import io.ontoaxis.aip.service.impl.ExecutionHistoryService;
import io.ontoaxis.app.integration.WorkflowLineage;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 在已执行两次整套迭代及一次单例场景的临时 PostgreSQL 中验证按授权汇总和分页，以及原始轨迹的定位。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ObservationFixtures {

	private static final String API = "/api/aip/observability/executions";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	/**
	 * @param context 测试上下文
	 */
	ObservationFixtures(AssertableApplicationContext context) {
		this.context = context;
	}

	/** 首页只取一条但汇总覆盖三次执行，搜索不应泄漏场景对象值。 */
	void verify(AuthenticatedIdentity actor) {
		var agents = read("?kind=AGENT&model=test&pageSize=1&includeResources=true");
		assertThat(agents.get("items").size()).isOne();
		assertThat(agents.at("/summary/executions").asInt()).isEqualTo(3);
		assertThat(agents.at("/summary/calls").asInt()).isEqualTo(3);
		assertThat(agents.toString()).doesNotContain("模拟回答", "shared-client", "shared-order");
		var row = agents.at("/items/0");
		assertThat(agents.at("/resources/0/resourceId").asString()).isEqualTo(row.get("resourceId").asString());
		assertThat(agents.at("/resources/0/calls").asInt()).isEqualTo(3);
		assertThat(agents.at("/summary/p95Ms").asLong()).isNotNegative();
		assertThat(read("?keyword=missing-resource").at("/summary/p95Ms").asLong()).isEqualTo(-1);
		var request = row.get("requestId").asString();
		var id = row.get("resourceId").asString();
		var filtered = read("?keyword=" + request + "&resourceId=" + id);
		assertThat(filtered.at("/summary/executions").asInt()).isOne();
		assertThat(read("?kind=AI_LOGIC&resourceId=" + id).at("/summary/executions").asInt()).isZero();
		assertThat(read("?kind=AI_LOGIC").at("/summary/executions").asInt()).isPositive();
		assertThat(read("?kind=AGENT&model=test&pageSize=1&page=2").at("/items/0/requestId").asString())
			.isNotEqualTo(request);
		http(this.context, "/api/aip/agent/" + id + "/runs/" + request + "/trace", null, 200);
		http(this.context, API + "?days=31", null, 422);
		http(this.context, API + "?minMs=50&maxMs=10", null, 422);
		assertThat(read("?kind=AGENT&release=0").at("/summary/executions").asInt()).isZero();
		String duration = row.get("elapsedMs").asString();
		assertThat(read("?release=1&keyword=" + request + "&minMs=" + duration + "&maxMs=" + duration)
			.at("/summary/executions")
			.asInt()).isOne();
		verifyScope(actor);
		verifyTrace(id, request);
	}

	/** 验证仅有图权限、仅有助手权限、跨身份源同标识等场景。 */
	private void verifyScope(AuthenticatedIdentity actor) {
		var monitor = this.context.getBean(ObservabilityService.class);
		var query = new ObservationQueryDTO("", "", "", "", "", 7, 1, 20, true, null, null, null);
		var denied = new EffectiveAuthorizationDTO(actor, Set.of(), Set.of("lineage:graph:read"), Map.of(), Map.of());
		assertThatThrownBy(() -> monitor.executions(denied, query)).isInstanceOf(BusinessException.class);
		var agent = new EffectiveAuthorizationDTO(actor, Set.of(), Set.of("aip:agent:read", "aip:observability:read"),
				Map.of(), Map.of());
		var result = monitor.executions(agent, query);
		assertThat(result.summary().executions()).isEqualTo(3);
		assertThat(result.resources()).isEmpty();
		assertThat(result.items()).allMatch(item -> "AGENT".equals(item.kind()));
		var other = new EffectiveAuthorizationDTO(
				new AuthenticatedIdentity("other-issuer", actor.subject(), actor.username()), Set.of(),
				agent.permissions(), Map.of(), Map.of());
		assertThat(monitor.executions(other, query).summary().executions()).isZero();
		var history = this.context.getBean(ExecutionHistoryService.class);
		var filter = new ExecutionFilterDTO("", "", "", 7, 1, 10);
		assertThatThrownBy(() -> history.list(denied, filter)).isInstanceOf(BusinessException.class);
		assertThat(history.list(other, filter).total()).isZero();
		var chains = history.list(agent, filter);
		assertThat(chains.total()).isPositive();
		for (var chain : chains.items()) {
			assertThat(chain.root().kind()).isEqualTo("AGENT");
			assertThat(chain.root().parentId()).isEmpty();
			var details = history.trace(agent, chain.traceId());
			assertThat(details.spans()).allMatch(s -> Set.of("AGENT", "MODEL").contains(s.kind()));
			assertThat(details.spans().getFirst().parentId()).isEmpty();
			assertThatThrownBy(() -> history.trace(other, chain.traceId())).isInstanceOf(BusinessException.class);
		}
		var lineage = this.context.getBean(WorkflowLineage.class);
		assertThat(lineage.graph(agent).viewerKey()).isNotBlank().isNotEqualTo(lineage.graph(other).viewerKey());
	}

	/** 真实已授权调用反查、筛选和分页。 */
	private void verifyTrace(String id, String request) {
		String prefix = "/api/aip/observability/traces";
		var trace = JSON
			.readTree(http(this.context, prefix + "/lookup?kind=AGENT&resourceId=" + id + "&requestId=" + request, null,
					200))
			.get("data");
		assertThat(trace.toString()).doesNotContain("模拟回答", "shared-order", "shared-client");
		var traceId = trace.get("traceId").asString();
		var page = JSON
			.readTree(http(this.context, prefix + "?kind=AGENT&keyword=" + request + "&pageSize=1", null, 200))
			.get("data");
		assertThat(page.get("total").asInt()).isOne();
		assertThat(page.at("/items/0/traceId").asString()).isEqualTo(traceId);
		assertThat(page.at("/items/0/spanCount").asInt()).isEqualTo(trace.get("spans").size());
		assertThat(trace.get("spans").toString()).contains("MODEL");
		http(this.context, prefix + "/" + traceId, null, 200);
		var logs = JSON
			.readTree(http(this.context, "/api/aip/observability/logs?kind=MODEL&keyword=" + request, null, 200))
			.get("data");
		assertThat(logs.get("total").asInt()).isEqualTo(2);
		assertThat(logs.at("/models/0/calls").asInt()).isOne();
		assertThat(logs.at("/items/0/traceId").asString()).isEqualTo(traceId);
		assertThat(logs.toString()).doesNotContain("模拟回答", "shared-client");
		http(this.context, "/api/aip/observability/logs?level=INVALID", null, 422);

		http(this.context, prefix + "?days=31", null, 422);
		http(this.context, prefix + "?kind=UNKNOWN", null, 422);
		http(this.context, prefix + "/" + java.util.UUID.randomUUID(), null, 404);
	}

	/**
	 * @param params 已编码的筛选参数
	 * @return 响应摘要
	 */
	private JsonNode read(String params) {
		return JSON.readTree(http(this.context, API + params, null, 200)).get("data");
	}

}
