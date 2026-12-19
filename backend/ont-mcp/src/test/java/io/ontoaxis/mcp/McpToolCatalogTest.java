package io.ontoaxis.mcp;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 用独立工具验证扩展契约，无需装配对象、Wiki 或 AIP。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class McpToolCatalogTest {

	private static final String ID = "e765cb59-99dc-4b52-b926-80bfea09b6e9";

	private static final Set<String> PERMISSIONS = Set.of("object:type:read", "object:instance:read");

	private static final Map<String, Object> ARGS = Map.of("id", ID, "version", 3);

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "user", "测试用户");

	private final McpToolProvider reports = () -> List.of(new McpTool("read_report", "按版本查询报告",
			Map.of("id", Map.of("type", "string"), "version", Map.of("type", "integer")), List.of("id", "version"),
			PERMISSIONS, List.of(new McpResource("REPORT", "id", "version")),
			(user, args, resources) -> user.subject()));

	private final McpToolCatalog catalog = new McpToolCatalog(List.of(reports));

	@Test
	void registersPermissionsAndVersionedResources() {
		assertThat(catalog.available(PERMISSIONS)).containsExactly("read_report");
		assertThat(catalog.available(Set.of("object:type:read"))).isEmpty();
		assertThat(catalog.supports("object:type:read", Set.of("object:type:read"))).isFalse();
		assertThat(catalog.supports("object:type:read", PERMISSIONS)).isTrue();
		assertThat(catalog.find("unknown")).isNull();
		assertThat(catalog.validResource("REPORT:" + ID + ":3")).isTrue();
		for (String invalid : List.of("UNREGISTERED:" + ID + ":3", "REPORT:" + ID, "REPORT:" + ID + ":0",
				"REPORT:" + ID + ":3:4", "REPORT:x:3"))
			assertThat(catalog.validResource(invalid)).isFalse();
		assertThatThrownBy(() -> new McpToolCatalog(List.of(reports, reports)))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void validatesInputsAndExactMachineGrantBeforeDispatch() {
		var tool = catalog.find("read_report");
		assertThat(tool.execute(actor, ARGS, null)).isEqualTo("user");
		assertThat(tool.execute(actor, ARGS, Set.of("REPORT:" + ID + ":3"))).isEqualTo("user");
		assertThatThrownBy(() -> tool.execute(actor, ARGS, Set.of("REPORT:" + ID + ":4")))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> tool.execute(actor, Map.of("id", ID), null)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> tool.execute(actor, Map.of("id", ID, "version", 3, "user", "other"), null))
			.isInstanceOf(BusinessException.class);
	}

}
