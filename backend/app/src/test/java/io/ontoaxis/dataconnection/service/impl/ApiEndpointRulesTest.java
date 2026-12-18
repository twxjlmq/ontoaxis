package io.ontoaxis.dataconnection.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.dto.ApiEndpointRulesDTO;
import io.ontoaxis.dataconnection.dto.SaveApiEndpointDTO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 验证接口路径、凭据边界和有界 JSON 提取，不依赖远程服务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ApiEndpointRulesTest {

	private final JsonMapper json = new JsonMapper();

	private final ApiEndpointRulesDTO rules = new ApiEndpointRulesDTO(Map.of("limit", "10"), "", "/data/items",
			Map.of("编号", "/user/id"));

	/**
	 * 已登记地址下允许追加普通路径段，不允许换主机、跳出目录或注入查询参数。
	 */
	@Test
	void acceptsOnlyRelativePathsUnderRegisteredSource() {
		ApiEndpointRules.validate(new SaveApiEndpointDTO("订单", "GET", "v1/orders", rules, true, 0, null));
		for (String path : List.of("//other.example", "https://other.example", "../orders", "v1/./items", "v1/%2f",
				"orders?q=a", "orders#account", "v1\\items")) {
			var input = new SaveApiEndpointDTO("订单", "GET", path, rules, true, 0, null);
			assertThat(assertThrows(BusinessException.class, () -> ApiEndpointRules.validate(input)).code())
				.isEqualTo("API_RULE_INVALID");
		}
	}

	/**
	 * 敏感键、认证头、重复 JSON 键及无效指针均不可保存。
	 */
	@Test
	void rejectsSensitiveOrAmbiguousInputBeforePersistence() {
		for (var invalid : List.of(new ApiEndpointRulesDTO(Map.of("x-api-key", "test"), "", "", Map.of()),
				new ApiEndpointRulesDTO(Map.of(), "{\"value\":\"Bearer example\"}", "", Map.of()),
				new ApiEndpointRulesDTO(Map.of(), "{\"nested\":[{\"secret\":\"test\"}]}", "", Map.of()),
				new ApiEndpointRulesDTO(Map.of(), "{\"id\":1,\"id\":2}", "", Map.of()),
				new ApiEndpointRulesDTO(Map.of(), "", "data", Map.of()))) {
			var input = new SaveApiEndpointDTO("订单", "POST", "", invalid, true, 0, null);
			assertThat(assertThrows(BusinessException.class, () -> ApiEndpointRules.validate(input)).code())
				.isEqualTo("API_RULE_INVALID");
		}
	}

	/**
	 * 响应中的认证头即便改名也不能进入预览或同步结果。
	 */
	@Test
	void rejectsEchoedCredentials() {
		var response = json.readTree("{\"value\":\"Basic example\"}");
		assertThat(assertThrows(BusinessException.class, () -> ApiEndpointRules.extract(response, rules, true)).code())
			.isEqualTo("API_RULE_INVALID");
	}

	/**
	 * 嵌套路径逐条提取且不丢失大整数精度，仅实时预览返回原始对象。
	 */
	@Test
	void mapsRelativeToEachRecordAndKeepsUnmappedDataOutOfSnapshots() {
		var response = json.readTree("""
				{"data":{"items":[{"user":{"id":9007199254740993,"name":"甲"}},{"user":{"id":2}}]}}
				""");
		var preview = ApiEndpointRules.extract(response, rules, true);
		assertThat(preview.recordCount()).isEqualTo(2);
		assertThat(json.readTree(preview.responseJson()).equals(response)).isTrue();
		var result = ApiEndpointRules.extract(response, rules, false);
		assertThat(result.recordsJson()).isEqualTo("[{\"编号\":9007199254740993},{\"编号\":2}]");
		assertThat(result.responseJson()).isEmpty();
	}

	/**
	 * 缺字段或超过条数上限时整批失败，禁止截断。
	 */
	@Test
	void rejectsPartialResultsMissingFieldsAndOversizedArrays() {
		var incomplete = json.readTree("""
				{"data":{"items":[{"user":{"id":1}},{}]}}
				""");
		assertThat(
				assertThrows(BusinessException.class, () -> ApiEndpointRules.extract(incomplete, rules, false)).code())
			.isEqualTo("API_FIELD_MISSING");
		var oversized = json.createArrayNode();
		for (int i = 0; i < 1001; i++) {
			oversized.add(i);
		}
		var root = new ApiEndpointRulesDTO(Map.of(), "", "", Map.of());
		assertThat(assertThrows(BusinessException.class, () -> ApiEndpointRules.extract(oversized, root, false)).code())
			.isEqualTo("API_RESULT_LIMIT");
	}

}
