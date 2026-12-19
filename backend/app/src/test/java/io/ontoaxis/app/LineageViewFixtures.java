package io.ontoaxis.app;

import java.util.Map;
import java.util.Set;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.workshop.service.impl.LineageViewService;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 真实 PG 校验修订冲突、可见性、只读共享和撤回。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class LineageViewFixtures {

	private LineageViewFixtures() {
	}

	static void verify(AssertableApplicationContext context, AuthenticatedIdentity actor) {
		var base = "/api/lineage/views";
		var payload = """
				{"id":"","version":0,"title":"销售视图","recipient":"viewer",
				"layout":{"entries":[{"key":"TABLE:table1","x":10,"y":20}],"mode":"资源类型","width":216}}
				""";
		var json = new JsonMapper();
		var first = json.readTree(http(context, base + "/save", payload, 200)).get("data");
		String id = first.get("id").asString();
		assertThat(http(context, base, null, 200)).contains("销售视图");
		http(context, base + "/save", payload.replace("table1", "missing"), 403);
		var service = context.getBean(LineageViewService.class);
		var target = new EffectiveAuthorizationDTO(new AuthenticatedIdentity(actor.issuer(), "viewer", "viewer"),
				Set.of(), Set.of("lineage:graph:read"), Map.of(), Map.of());
		assertThat(service.list(target, "", 1)).isEmpty();
		var next = payload.replace("\"id\":\"\"", "\"id\":\"" + id + "\"")
			.replace("\"version\":0", "\"version\":1")
			.replace("TABLE:table1", "TEXT:00000000-0000-0000-0000-000000000001")
			.replace("\"x\":10", "\"note\":\"说明\",\"x\":10");
		http(context, base + "/save", next, 200);
		assertThat(service.list(target, "", 1)).hasSize(1).allMatch(v -> !v.owned() && v.recipient().isEmpty());
		assertThat(service.list(target, id, 1)).isEmpty();
		http(context, base + "/save", next, 409);
		http(context, base + "/save", next.replace("\"version\":1", "\"version\":2").replace("viewer", ""), 200);
		assertThat(service.list(target, "", 1)).isEmpty();
		assertThat(json.readTree(http(context, base + "?id=" + id, null, 200)).get("data").size()).isEqualTo(3);
		http(context, base + "/" + id + "/delete", "{\"version\":3}", 200);
		assertThat(http(context, base, null, 200)).doesNotContain("销售视图");
	}

}
