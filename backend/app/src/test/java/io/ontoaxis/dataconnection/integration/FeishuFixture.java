package io.ontoaxis.dataconnection.integration;

import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 飞书 HTTP 边界替身，使用真实的地址校验、授权码处理和访问令牌轮换逻辑。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class FeishuFixture extends RemoteSourceClient {

	private final JsonMapper json = new JsonMapper();

	private int grants;

	/**
	 * 只放行平台固定域名。
	 */
	public FeishuFixture() {
		super(Set.of("open.feishu.cn"));
	}

	@Override
	JsonNode requestFeishuToken(Map<String, String> fields) {
		assertThat(fields).containsEntry("client_id", "test-app").containsEntry("client_secret", "demo-secret");
		if ("authorization_code".equals(fields.get("grant_type"))) {
			assertThat(fields.get("code_verifier")).hasSize(43);
			assertThat(fields.get("code")).isEqualTo("test-code");
		}
		else {
			assertThat(fields).containsEntry("grant_type", "refresh_token").containsEntry("refresh_token", "refresh-1");
		}
		grants++;
		return json.readTree(
				"""
						{"code":0,"access_token":"access-%d","refresh_token":"refresh-%d","token_type":"Bearer","expires_in":7200}
						"""
					.formatted(grants, grants));
	}

	@Override
	public JsonNode fetchApi(String address, String method, Map<String, String> query, String body,
			RemoteAuthDTO auth) {
		assertThat(address).isEqualTo("https://open.feishu.cn/open-apis/docx/v1/documents/TestDoc123/raw_content");
		assertThat(method).isEqualTo("GET");
		assertThat(auth.secret()).isEqualTo("access-" + grants);
		return json.readTree("""
				{"code":0,"data":{"content":"hello"}}
				""");
	}

}
