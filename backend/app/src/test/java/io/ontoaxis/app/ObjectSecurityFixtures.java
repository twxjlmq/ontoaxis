package io.ontoaxis.app;

import java.util.List;
import java.util.UUID;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import org.jooq.DSLContext;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import tools.jackson.databind.json.JsonMapper;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.dto.ObjectSetSummaryDTO;
import io.ontoaxis.object.service.impl.SavedObjectSetService;
import io.ontoaxis.object.service.impl.ObjectExplorerService;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 在真实 PostgreSQL 上验证跨主体行过滤、同一人物的不同逐行授权、字段推断及撤权。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ObjectSecurityFixtures {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String POLICY = """
			{"version":0,"typeVersion":1,"enabled":true,
			"masks":[{"property":"client","kind":"PHONE","symbol":"*","prefix":0,"suffix":0}],
			"rules":[
			{"name":"本人","subjectKind":"USER","subject":"admin","subjectName":"负责人","match":"ALL",
			 "groups":[{"match":"ALL","conditions":[{"property":"number","operator":"EQ","source":"CONSTANT","values":["A"]}]}],
			 "plain":["number","client"],"masked":[]},
			{"name":"部门","subjectKind":"USER","subject":"admin","subjectName":"负责人","match":"ALL",
			 "groups":[{"match":"ALL","conditions":[{"property":"number","operator":"IN","source":"CONSTANT","values":["A","B"]}]}],
			 "plain":["number"],"masked":["client"]},
			{"name":"访客","subjectKind":"USER","subject":"visitor","subjectName":"访客","match":"ALL",
			 "groups":[{"match":"ALL","conditions":[{"property":"number","operator":"EQ","source":"CONSTANT","values":["B"]}]}],
			 "plain":[],"masked":["client"]}
			]}
			""";

	private static final String QUERY = """
			{"page":1,"pageSize":20,"search":"","filters":[],"sort":"","descending":false}
			""";

	private ObjectSecurityFixtures() {
	}

	/** 核对每个入口及授权变化后的重复读取。 */
	static void verify(AssertableApplicationContext context, AuthenticatedIdentity actor) {
		String type = ObjectLinkFixtures.type(context, "SecOrder");
		String policy = "/api/object/security/" + type;
		String browse = "/api/object/instance/" + type;
		var db = context.getBean(DSLContext.class);
		ObjectLinkFixtures.instance(db, type, "A", "13812345678");
		String b = ObjectLinkFixtures.instance(db, type, "B", "13987654321");
		String c = ObjectLinkFixtures.instance(db, type, "C", "13000000000");
		var preview = http(context, policy + "/preview", """
				{"policy":%s,"subjectKind":"USER","subject":"","objectId":"%s"}
				""".formatted(POLICY, b), 200);
		assertThat(preview).contains("client", "masked").doesNotContain("13987654321");
		http(context, policy + "/save", POLICY, 200);
		http(context, policy + "/save", POLICY, 409);
		assertThat(http(context, browse + "/schema", null, 200)).contains("searchable", "masked", "client");
		assertThat(http(context, browse + "/query", QUERY, 200)).contains("13812345678", "139****4321")
			.doesNotContain("13987654321", "13000000000");
		var detail = http(context, browse + "/" + b + "/detail", null, 200);
		assertThat(detail).contains("139****4321").doesNotContain("13987654321");
		http(context, browse + "/" + c + "/detail", null, 404);
		http(context, browse + "/query", QUERY.replace("\"sort\":\"\"", "\"sort\":\"client\""), 422);
		var visitor = new AuthenticatedIdentity(actor.issuer(), "visitor", "访客");
		var reader = context.getBean(ObjectExplorerService.class);
		var q = new ObjectQueryDTO("", List.of(), "", false, 1, 1);
		assertThat(reader.types(visitor, "SecOrder", 1, 10).total()).isOne();
		assertThat(reader.countQuery(visitor, type, q)).isOne();
		assertThat(reader.members(visitor, type, q, 10)).containsOnlyKeys(b);
		var page = reader.query(visitor, type, q);
		assertThat(page.total()).isOne();
		var item = page.items().getFirst();
		assertThat(item.properties()).containsOnlyKeys("client").containsEntry("client", "139****4321");
		assertThat(item.title()).isEqualTo(b);
		assertThat(item.businessKey()).isEmpty();
		assertThat(reader.countQuery(visitor, type, new ObjectQueryDTO("13987654321", List.of(), "", false, 1, 10)))
			.isZero();
		assertThatThrownBy(() -> reader.query(new AuthenticatedIdentity("foreign", "visitor", "外部"), type, q))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> reader.query(new AuthenticatedIdentity(actor.issuer(), "unknown", "其他"), type, q))
			.isInstanceOf(BusinessException.class);
		var sets = context.getBean(SavedObjectSetService.class);
		var personal = new ObjectSetSummaryDTO("", type, "我的访客集合", "", "STATIC", 0, null);
		var saved = sets.save(visitor, new SavedObjectSetDTO(personal, q, List.of(b)));
		assertThat(saved.ids()).containsExactly(b);
		assertThatThrownBy(() -> sets.save(visitor, new SavedObjectSetDTO(personal, q, List.of(c))))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> sets.detail(actor, saved.summary().id(), 0)).isInstanceOf(BusinessException.class);
		String empty = """
				{"version":1,"typeVersion":1,"enabled":true,"rules":[],"masks":[]}
				""";
		http(context, policy + "/save", empty, 200);
		assertThatThrownBy(() -> sets.detail(visitor, saved.summary().id(), 0)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> sets.delete(actor, saved.summary().id(), 1)).isInstanceOf(BusinessException.class);
		sets.delete(visitor, saved.summary().id(), 1);

		assertThat(reader.types(visitor, "SecOrder", 1, 10).total()).isZero();
		http(context, browse + "/query", QUERY, 404);
		assertThatThrownBy(() -> reader.query(visitor, type, q)).isInstanceOf(BusinessException.class);
		verifyRoleAndVersion(context, actor);
		var history = context.getBean(io.ontoaxis.object.service.ObjectEventFeed.class);
		var aggregate = ObjectLinkFixtures.type(context, "HistoryOrder");
		assertThat(history.restrictedHistory(actor, aggregate)).isFalse();
		db.execute(
				"update ont_object_type set definition=jsonb_set(definition,'{properties,1,display}',to_jsonb('HIDDEN'::text)) where id=?",
				UUID.fromString(aggregate));
		assertThat(history.restrictedHistory(actor, aggregate)).isTrue();
	}

	/** 同编码重建不能继承旧授权，模型版本变化须在策略详情中显式提示。 */
	private static void verifyRoleAndVersion(AssertableApplicationContext context, AuthenticatedIdentity actor) {
		var type = ObjectLinkFixtures.type(context, "SecRoleOrder");
		String policy = "/api/object/security/" + type;
		String query = "/api/object/instance/" + type + "/query";
		var roles = context.getBean(RoleManagementService.class);
		var members = context.getBean(RoleMemberService.class);
		var metadata = BusinessWriteFixtures.metadata();
		var role = roles.createRole("sec_order", "订单读取", true, metadata);
		members.assignRoleMembers(role.id(), actor.issuer(), List.of(actor.subject()), metadata);
		String body = """
				{"version":0,"typeVersion":1,"enabled":true,"masks":[],"rules":[
				  {"name":"订单","subjectKind":"ROLE","subject":"%s","subjectName":"订单读取",
				  "match":"ALL","groups":[],"plain":["number"],"masked":[]}]}
				""";
		http(context, policy + "/save", body.formatted(role.code()), 400);
		var result = JSON.readTree(http(context, policy + "/save", body.formatted(role.id()), 200));
		assertThat(result.at("/data/stale").asBoolean()).isFalse();
		http(context, query, QUERY, 200);
		members.revokeRoleMember(role.id(), actor.issuer(), actor.subject(), metadata);
		roles.deleteRole(role.id(), metadata);
		var replacement = roles.createRole(role.code(), role.name(), true, metadata);
		assertThat(replacement.id()).isNotEqualTo(role.id());
		members.assignRoleMembers(replacement.id(), actor.issuer(), List.of(actor.subject()), metadata);
		http(context, query, QUERY, 404);
		context.getBean(DSLContext.class)
			.execute("update ont_object_type set version=version+1 where id=?", UUID.fromString(type));
		var detail = JSON.readTree(http(context, policy, null, 200)).get("data");
		assertThat(detail.get("stale").asBoolean()).isTrue();
		assertThat(detail.get("typeVersion").asInt()).isEqualTo(2);
	}

}
