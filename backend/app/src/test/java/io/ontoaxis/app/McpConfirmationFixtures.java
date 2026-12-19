package io.ontoaxis.app;

import io.ontoaxis.mcp.McpToolCatalog;

import java.util.Map;
import java.util.UUID;
import io.ontoaxis.access.security.ExternalAuthentication;
import io.ontoaxis.access.security.ExternalAuthenticationManager;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.aip.dto.McpConfirmationStatusDTO;
import io.ontoaxis.aip.service.impl.McpConfirmationService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import org.jooq.DSLContext;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import tools.jackson.databind.json.JsonMapper;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 临时 PostgreSQL 验证真实个人令牌、请求去重、本人确认、审批及令牌撤销。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class McpConfirmationFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String PATH = "/api/aip/mcp/confirmations";

	private McpConfirmationFixtures() {
	}

	/** 本人确认前，一律不得生成动作记录、审批任务或对象。 */
	static void verify(AssertableApplicationContext context) {
		var actor = context.getBean(CurrentIdentityProvider.class).getCurrentIdentity();
		var db = context.getBean(DSLContext.class);
		var actions = new ActionFixtures(context, ignored -> {
		});
		String type = ObjectLinkFixtures.type(context, "McpPurchase");
		var action = id(actions.define("McpCreate", "CREATE", type, "", "", ""));
		var credential = token(context, context.getBean(McpToolCatalog.class).required("execute_action"));
		var legacy = token(context, context.getBean(McpToolCatalog.class).required("preview_action"));
		String key = UUID.randomUUID().toString();
		assertThatThrownBy(() -> request(context, legacy, action, key, "001")).isInstanceOf(BusinessException.class);
		var first = request(context, credential, action, key, "001");
		assertThat(first.status()).isEqualTo("WAITING_CONFIRMATION");
		assertThat(request(context, credential, action, key, "001")).isEqualTo(first);
		assertThatThrownBy(() -> request(context, credential, action, key, "002"))
			.isInstanceOf(BusinessException.class);
		assertThat(db.fetchSingle("select count(*) from ont_action_run").get(0, Integer.class)).isZero();
		assertThat(JSON.readTree(http(context, PATH, null, 200)).at("/data/total").asInt()).isOne();
		String detail = PATH + "/" + first.id();
		assertThat(JSON.readTree(http(context, detail, null, 200)).at("/data/preview/after/number").asString())
			.isEqualTo("001");
		assertThat(JSON.readTree(http(context, detail + "/confirm", "{}", 200)).at("/data/status").asString())
			.isEqualTo("SUCCEEDED");
		assertThat(request(context, credential, action, key, "001").status()).isEqualTo("SUCCEEDED");
		http(context, detail + "/confirm", "{}", 404);
		assertThat(db.fetchSingle("select count(*) from ont_object_instance").get(0, Integer.class)).isOne();

		actions.prepareReviewer(actor, "selected");
		var reviewed = id(actions.define("McpCreateReviewed", "CREATE", type, "", "selected", ""));
		var proposal = request(context, credential, reviewed, UUID.randomUUID().toString(), "002");
		assertThat(JSON.readTree(http(context, PATH + "/" + proposal.id() + "/confirm", "{}", 200))
			.at("/data/status")
			.asString()).isEqualTo("PENDING");
		assertThat(db.fetchSingle("select count(*) from ont_object_instance").get(0, Integer.class)).isOne();

		var expired = request(context, credential, action, UUID.randomUUID().toString(), "003");
		db.execute("update ont_aip_mcp_confirmation set expires_at=now() where id=?", UUID.fromString(expired.id()));
		http(context, PATH + "/" + expired.id() + "/confirm", "{}", 404);
		var revoked = request(context, credential, action, UUID.randomUUID().toString(), "004");
		context.getBean(CredentialService.class)
			.revokeToken(actor, credential.credential().id(), credential.credential().version());
		http(context, PATH + "/" + revoked.id() + "/confirm", "{}", 409);
		http(context, PATH + "/" + revoked.id() + "/reject", "{}", 200);
		assertThat(db.fetchSingle("select count(*) from ont_object_instance").get(0, Integer.class)).isOne();
		assertThat(db.fetchSingle("select count(*) from ont_aip_mcp_confirmation where command is not null")
			.get(0, Integer.class)).isZero();
	}

	private static String id(String path) {
		return path.substring(path.lastIndexOf('/') + 1);
	}

	/**
	 * 按实际授权范围签发并验证测试令牌。
	 * @param context 已登录的隔离应用
	 * @param scopes 申请权限
	 * @return 已认证主体
	 */
	static ExternalAuthentication token(AssertableApplicationContext context, java.util.Set<String> scopes) {
		String body = JSON.writeValueAsString(Map.of("name", "确认测试" + scopes.size(), "scopes", scopes));
		var response = JSON.readTree(http(context, "/api/access/personal-token/create", body, 200));
		return (ExternalAuthentication) context.getBean(ExternalAuthenticationManager.class)
			.authenticate(new BearerTokenAuthenticationToken(response.at("/data/token").asString()));
	}

	/**
	 * 切换为外部凭据发起创建申请，返回前恢复登录身份。
	 * @param context 测试应用
	 * @param token 个人令牌
	 * @param actionId 动作类型
	 * @param requestId 幂等标识
	 * @param number 待创建对象编号
	 * @return 当前申请状态
	 */
	static McpConfirmationStatusDTO request(AssertableApplicationContext context, ExternalAuthentication token,
			String actionId, String requestId, String number) {
		return request(context, token,
				Map.of("actionId", actionId, "requestId", requestId, "version", 1, "values", Map.of("number", number)));
	}

	/** 通过受限个人凭据申请动作，外部身份不能替代用户确认。 */
	static McpConfirmationStatusDTO request(AssertableApplicationContext context, ExternalAuthentication token,
			Map<String, Object> arguments) {
		var security = SecurityContextHolder.getContext();
		var old = security.getAuthentication();
		try {
			security.setAuthentication(token);
			var result = (McpConfirmationStatusDTO) context.getBean(McpToolCatalog.class)
				.find("execute_action")
				.execute(token.getPrincipal(), arguments, null);
			if ("WAITING_CONFIRMATION".equals(result.status()))
				assertThatThrownBy(
						() -> context.getBean(McpConfirmationService.class).confirm(token.getPrincipal(), result.id()))
					.isInstanceOf(BusinessException.class);
			return result;
		}
		finally {
			security.setAuthentication(old);
		}
	}

}
