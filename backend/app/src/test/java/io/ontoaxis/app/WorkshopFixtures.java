package io.ontoaxis.app;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import io.ontoaxis.aip.service.impl.ExecutionHistoryService;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.RoleManagementService;
import io.ontoaxis.basic.service.RoleMemberService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static io.ontoaxis.app.AccessManagementTest.http;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 使用真实对象、动作和 Logic 发布版本验证 Workshop 的写入、运行、权限和审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class WorkshopFixtures {

	private static final String ROOT = "/api/workshop/app";

	private static final JsonMapper JSON = new JsonMapper();

	private final AssertableApplicationContext context;

	private final Consumer<String> login;

	private final DSLContext db;

	/** 在同一隔离库切换真实 MVC 会话。 */
	WorkshopFixtures(AssertableApplicationContext context, Consumer<String> login) {
		this.context = context;
		this.login = login;
		this.db = context.getBean(DSLContext.class);
	}

	/** 覆盖从选择对象到发布、权限重查和回退的完整路径。 */
	void verify(AuthenticatedIdentity owner) {
		var actions = new ActionFixtures(context, login);
		String type = ObjectLinkFixtures.type(context, "WorkshopOrder");
		String create = actions.define("WorkshopCreate", "CREATE", type, "", "", "");
		String edit = actions.define("WorkshopEdit", "EDIT", type, "", "", "");
		String object = call(create + "/execute", actions.request("", 0, Map.of("number", "original")))
			.at("/result/objectId")
			.asString();
		call(create + "/execute", actions.request("", 0, Map.of("number", "second")));
		verifySets(type);
		verifyAnalysis(type, object);
		String function = call("/api/logic/function/create", """
				{"version":0,"definition":{"code":"WorkshopTitle","name":"标题","description":"",
				"inputs":[{"name":"key","type":"STRING","description":""}],
				"blocks":[{"name":"upper","operator":"UPPER","arguments":[{"kind":"REF","value":"key"}]}],
				"outputType":"STRING","tests":[]}}
				""").at("/summary/id").asString();
		call("/api/logic/function/" + function + "/publish", version(1));
		String body = """
				{"name":"订单工作台","description":"查询与处理",
				"variables":[{"id":"orders","name":"订单","kind":"OBJECT_SET","typeId":"%s","value":""},
				            {"id":"numbers","name":"可选单号","kind":"STRING_ARRAY","typeId":"","value":"","values":["original","second"]},
				            {"id":"chosen","name":"选中单号","kind":"STRING_ARRAY","typeId":"","value":"","values":[]}],
				"pages":[{"id":"page","name":"首页","sections":[{"id":"area","name":"待办","columns":2,"widgets":[
				{"id":"table","name":"订单","kind":"TABLE","source":"orders","fields":["number"],"text":"",
				 "refId":"","version":0,"bindings":{}},
				{"id":"title","name":"标题","kind":"FUNCTION","source":"orders","fields":[],"text":"",
				 "refId":"%s","version":1,"bindings":{"key":"$field.number"}},
				{"id":"change","name":"修改","kind":"ACTION","source":"orders","fields":[],"text":"",
				 "refId":"%s","version":1,"bindings":{}},
				            {"id":"picker","name":"选择单号","kind":"DROPDOWN","source":"","fields":[],"text":"",
				             "refId":"","version":0,"bindings":{},"control":{"variable":"chosen","multiple":true,
				             "optionsVariable":"numbers","filterSource":"orders","filterProperty":"number","options":[],
				             "presentation":"INLINE","multiline":false,"placeholder":""}}]}]}]}
				"""
			.formatted(type, function, edit.substring(edit.lastIndexOf('/') + 1));
		String id = call(ROOT + "/create", draft(0, body)).at("/summary/id").asString();
		String path = ROOT + "/" + id;
		http(context, path + "/run", null, 404);
		assertThat(call(ROOT + "/list?q=工作台&page=1&pageSize=20", null).get("total").asInt()).isOne();
		assertThat(call(path + "/function", execution(0, 1, object)).get("value").asString()).isEqualTo("ORIGINAL");
		String tampered = execution(0, 1, object).replace("}", ",\"inputs\":{\"key\":\"fake\"}}");
		http(context, path + "/function", tampered, 400);
		call(path + "/publish", version(1));
		var published = call(path + "/run", null);
		assertThat(published.at("/summary/release").asLong()).isOne();
		assertThat(published.at("/definition/variables/1/values/1").asString()).isEqualTo("second");
		assertThat(published.at("/definition/pages/0/sections/0/widgets/3/control/optionsVariable").asString())
			.isEqualTo("numbers");
		assertThat(call(path + "/function", execution(1, 2, object)).get("value").asString()).isEqualTo("ORIGINAL");
		http(context, path + "/function", execution(1, 2, ""), 422);
		http(context, path + "/publish", version(1), 409);
		String second = body.replace("订单工作台", "跟进工作台").replace("$field.number", "draft");
		call(path + "/update", draft(2, second));
		http(context, path + "/function", execution(0, 2, object), 409);
		assertThat(call(path + "/function", execution(1, 2, object)).get("value").asString()).isEqualTo("ORIGINAL");
		assertThat(call(path + "/function", execution(0, 3, "")).get("value").asString()).isEqualTo("DRAFT");
		call(path + "/publish", version(3));
		http(context, path + "/function", execution(1, 2, object), 409);
		call(path + "/update", draft(4, second.replace("跟进工作台", "独立草稿")));
		call(path + "/rollback", "{\"version\":5,\"release\":1}");
		assertThat(call(path + "/detail", null).at("/definition/name").asString()).isEqualTo("独立草稿");
		assertThat(call(path + "/run", null).at("/definition/name").asString()).isEqualTo("订单工作台");
		assertThat(call(path + "/detail?release=2", null).at("/definition/name").asString()).isEqualTo("跟进工作台");
		assertThat(call(path + "/function", execution(3, 6, object)).get("value").asString()).isEqualTo("ORIGINAL");
		String copy = ROOT + "/" + call(path + "/copy", version(6)).at("/summary/id").asString();
		http(context, copy + "/run", null, 404);
		http(context, copy + "/delete", version(2), 409);
		http(context, copy + "/delete", version(1), 200);
		http(context, copy + "/detail", null, 404);
		call(path + "/update", draft(6, body.replace("$field.number", "$field.hidden")));
		http(context, path + "/publish", version(7), 422);
		assertThat(call(path + "/run", null).at("/summary/release").asLong()).isEqualTo(3);
		assertThat(db.fetchSingle("select count(*) from ont_logic_run where caller='WORKSHOP'").get(0, Long.class))
			.isEqualTo(5);
		assertThat(db.fetch("""
				select app.release_no from ont_logic_run r
				join ont_aip_execution_span f on f.request_id=r.id::text and f.kind='FUNCTION'
				join ont_aip_execution_span app on app.id=f.parent_id and app.trace_id=f.trace_id
				where r.caller='WORKSHOP' and app.kind='WORKSHOP' and app.resource_id=? and f.resource_id=?
				""", id, function).getValues(0, Long.class)).containsExactlyInAnyOrder(0L, 0L, 1L, 1L, 3L);
		var history = context.getBean(ExecutionHistoryService.class);
		var grant = new EffectiveAuthorizationDTO(owner, Set.of(),
				Set.of("aip:observability:read", "workshop:app:read", "logic:function:read"), Map.of(), Map.of());
		var traceId = db.fetchSingle("""
				select trace_id from ont_aip_execution_span
				where kind='WORKSHOP' and resource_id=? and release_no=3
				""", id).get(0, String.class);
		assertThat(history.trace(grant, traceId).spans()).extracting(span -> span.kind())
			.containsExactlyInAnyOrder("WORKSHOP", "FUNCTION");
		verifyChartFunctions();
		verifySetFunctions(type, object);
		verifyAccess(owner, path);
		http(context, edit + "/delete", version(1), 409);
		db.execute("""
				update ont_object_type set definition=jsonb_set(definition,'{properties,1,display}','"HIDDEN"')
				where id=cast(? as uuid)
				""", type);
		http(context, path + "/rollback", "{\"version\":7,\"release\":1}", 422);
		http(context, path + "/delete", version(7), 200);
		assertThat(history.trace(grant, traceId).spans()).singleElement().satisfies(span -> {
			assertThat(span.kind()).isEqualTo("FUNCTION");
			assertThat(span.parentId()).isEmpty();
		});
		http(context, edit + "/delete", version(1), 200);
		http(context, path + "/run", null, 404);
		assertThat(db.fetch("""
				select operation from sys_change_audit_log where resource_type='WORKSHOP_APP'
				and resource_id=? and actor_subject=?
				""", id, owner.subject()).getValues(0, String.class)).containsExactlyInAnyOrder("CREATE", "PUBLISH",
				"UPDATE", "PUBLISH", "UPDATE", "ROLLBACK", "UPDATE", "DELETE");
	}

	/**
	 * 无对象来源的 XY 图从应用快照执行二维和三维聚合，不允许通过图层序号覆盖绑定。
	 */
	private void verifyChartFunctions() {
		String monthly = chartFunction(2);
		String regions = chartFunction(3);
		String body = """
				{"name":"月度图表","description":"","variables":[],
				 "pages":[{"id":"page","name":"首页","sections":[{"id":"area","name":"指标","columns":1,"widgets":[
				 {"id":"chart","name":"趋势","kind":"XY","source":"","fields":[],"text":"","refId":"",
				  "version":0,"bindings":{},"analysis":{"operator":"COUNT","measure":"","display":"SCATTER",
				  "leftScale":"LOGARITHMIC","rightScale":"LINEAR",
				  "function":{"refId":"%s","version":1,"bindings":{"amounts":"[1,2]"}},
				  "layers":[{"name":"区域","source":"","fields":[],"operator":"COUNT","measure":"","display":"LINE",
				  "axis":"RIGHT","function":{"refId":"%s","version":1,"bindings":{"amounts":"[3,4]"}}}]}}
				 ]}]}]}
				""".formatted(monthly, regions);
		http(context, ROOT + "/create", draft(0, body.replace("LOGARITHMIC", "INVALID")), 400);
		String path = ROOT + "/" + call(ROOT + "/create", draft(0, body)).at("/summary/id").asString();
		call(path + "/publish", version(1));
		var options = call(path + "/run", null).at("/definition/pages/0/sections/0/widgets/0/analysis");
		assertThat(options.at("/leftScale").asString()).isEqualTo("LOGARITHMIC");
		assertThat(options.at("/layers/0/function/refId").asString()).isEqualTo(regions);
		String input = """
				{"release":1,"version":2,"widgetId":"chart","objectId":"","layer":0}
				""";
		String url = path + "/function";
		var first = call(url, input);
		assertThat(first.get("type").asString()).isEqualTo("AGGREGATION_2D");
		assertThat(JSON.readTree(first.get("value").asString()).at("/1/value").asString()).isEqualTo("2");
		var second = call(url, input.replace(":0}", ":1}"));
		assertThat(second.get("type").asString()).isEqualTo("AGGREGATION_3D");
		var buckets = JSON.readTree(second.get("value").asString());
		assertThat(buckets.at("/0/keys/1").asString()).isEqualTo("East");
		assertThat(buckets.at("/0/value").asString()).isEqualTo("3");
		http(context, url, input.replace(":0}", ":2}"), 404);
		http(context, url, input.replace(":0}", ":-1}"), 400);
		http(context, url, input.replace(",\"layer\":0", ""), 404);
		http(context, url, input.replace(":0}", ":0,\"bindings\":{}}"), 400);
		http(context, url, input.replace("\"version\":2", "\"version\":1"), 409);
		call(path + "/delete", version(2));
	}

	/**
	 * @param dimensions 返回的维数，二维为月度统计，三维附带区域
	 * @return 已发布的聚合函数标识
	 */
	private String chartFunction(int dimensions) {
		String segment = dimensions == 3 ? """
				{"kind":"STRING_LIST","value":"[\\"East\\",\\"West\\"]"},
				""" : "";
		String function = call("/api/logic/function/create", """
				{"version":0,"definition":{"code":"WorkshopTrend%1$d","name":"月度统计%1$d","description":"",
				"inputs":[{"name":"amounts","type":"NUMBER_LIST","description":""}],
				"blocks":[{"name":"trend","operator":"AGGREGATE_%1$dD","arguments":[
				{"kind":"STRING_LIST","value":"[\\"Jan\\",\\"Feb\\"]"},%2$s{"kind":"REF","value":"amounts"}]}],
				"outputType":"AGGREGATION_%1$dD","tests":[]}}
				""".formatted(dimensions, segment)).at("/summary/id").asString();
		call("/api/logic/function/" + function + "/publish", version(1));
		return function;
	}

	/**
	 * 走实际发布入口，普通函数接收选择器输出，图层函数按订单与选择器的差集汇总。
	 * @param type 订单对象类型
	 * @param object 可选择的订单
	 */
	private void verifySetFunctions(String type, String object) {
		String count = setFunction(type, false);
		String chart = setFunction(type, true);
		verifySavedFunction(type, count);
		String execute = "/api/logic/function/" + count + "/execute";
		String all = """
				{"release":1,"inputs":{"rows":""}}
				""";
		assertThat(call(execute, all).get("value").asString()).isEqualTo("2");
		String search = """
				{"release":1,"inputs":{"rows":"second"}}
				""";
		assertThat(call(execute, search).get("value").asString()).isEqualTo("1");
		http(context, execute, "{\"release\":1,\"inputs\":{}}", 422);
		String definition = """
				{"name":"订单集合分析","description":"","variables":[
				 {"id":"orders","name":"订单","kind":"OBJECT_SET","typeId":"%1$s","value":""},
				 {"id":"selected","name":"已选","kind":"OBJECT_SET","typeId":"%1$s","value":""},
				 {"id":"remaining","name":"未选","kind":"OBJECT_SET","typeId":"%1$s","value":"",
				  "transform":{"kind":"SUBTRACT","left":"orders","right":"selected"}}],
				 "pages":[{"id":"home","name":"首页","sections":[{"id":"panel","name":"详情","columns":1,"widgets":[
				 {"id":"picker","name":"订单选择","kind":"OBJECT_SELECTOR","source":"orders","selection":"selected",
				  "fields":["number"],"text":"","refId":"","version":0,"bindings":{}},
				 {"id":"total","name":"已选数量","kind":"FUNCTION","source":"","fields":[],"text":"",
				  "refId":"%2$s","version":1,"bindings":{"rows":"$set.selected"}},
				 {"id":"breakdown","name":"未选明细","kind":"XY","source":"","fields":[],"text":"","refId":"",
				  "version":0,"bindings":{},"analysis":{"operator":"COUNT","measure":"","display":"BAR",
				  "function":{"refId":"%3$s","version":1,"bindings":{"rows":"$set.remaining"}}}}
				 ]}]}]}
				""".formatted(type, count, chart);
		http(context, ROOT + "/create", draft(0, definition.replace("$set.selected", "$set.unknown")), 422);
		String other = ObjectLinkFixtures.type(context, "WorkshopOther");
		String path = ROOT + "/"
				+ call(ROOT + "/create", draft(0, definition.replace(type, other))).at("/summary/id").asString();
		http(context, path + "/publish", version(1), 422);
		call(path + "/update", draft(1, definition));
		call(path + "/publish", version(2));
		String url = path + "/function";
		String selected = """
				{"release":1,"version":3,"widgetId":"total","objectId":"","objectSets":{"selected":{
				 "page":1,"pageSize":1,"sort":"","descending":false,"search":"","filters":[],
				 "expression":[{"operator":"MATCH","search":"","filters":[],"ids":[]}]}}}
				""";
		assertThat(call(url, selected).get("value").asString()).isEqualTo("0");
		String oneId = "\"ids\":[\"" + object + "\"]";
		assertThat(call(url, selected.replace("\"ids\":[]", oneId)).get("value").asString()).isEqualTo("1");
		http(context, url, selected.replace(",\"ids\":[]", ""), 422);
		http(context, url, selected.replace("\"selected\"", "\"orders\""), 422);
		http(context, url, selected.replace("\"selected\":", "\"orders\":null,\"selected\":"), 400);
		http(context, url, selected.replace("\"selected\":", "\"orders\":{\"page\":1,\"pageSize\":1,\"sort\":\"\","
				+ "\"descending\":false,\"search\":\"\",\"filters\":[]},\"selected\":"), 422);
		http(context, url, selected.replace("MATCH", "INVALID"), 400);
		String remaining = """
				{"release":1,"version":3,"widgetId":"breakdown","layer":0,"objectId":"","objectSets":{"remaining":{
				 "page":1,"pageSize":1,"sort":"","descending":false,"search":"","filters":[],
				 "expression":[{"operator":"MATCH","search":"","filters":[]},
				 {"operator":"MATCH","search":"","filters":[],"ids":[]},
				 {"operator":"SUBTRACT","search":"","filters":[]}]}}}
				""";
		assertThat(JSON.readTree(call(url, remaining).get("value").asString()).size()).isEqualTo(2);
		var groups = JSON.readTree(call(url, remaining.replace("\"ids\":[]", oneId)).get("value").asString());
		assertThat(groups.size()).isOne();
		assertThat(groups.at("/0/keys/0").asString()).isEqualTo("second");
		String filter = "\"filters\":[{\"property\":\"number\",\"operator\":\"EQ\",\"value\":\"original\"}]";
		String filtered = remaining.replaceFirst("\"filters\":\\[\\]", filter);
		assertThat(JSON.readTree(call(url, filtered).get("value").asString()).size()).isOne();
		http(context, url, filtered.replace("number", "unavailable"), 422);
		http(context, url, remaining.replace("SUBTRACT", "UNION"), 422);
		http(context, url, remaining.replace(",\"ids\":[]", ""), 422);
		call(path + "/delete", version(3));
	}

	/** 验证应用发布后集合的固定范围、引用保护、运行参数复核和结果变量类型。 */
	private void verifySavedFunction(String type, String count) {
		String set = call("/api/object/set/create", """
				{"typeId":"%s","name":"指定订单","description":"","version":0,"kind":"DYNAMIC","ids":[],
				"query":{"search":"second","filters":[],"sort":"","descending":false,"page":1,"pageSize":20}}
				""".formatted(type)).at("/summary/id").asString();
		String definition = """
				{"name":"固定范围","description":"","variables":[
				    {"id":"orders","name":"订单","kind":"OBJECT_SET","typeId":"%s","value":"","savedSetId":"%s","savedSetVersion":1},
				    {"id":"answer","name":"数量","kind":"NUMBER","typeId":"","value":"0"}],
				 "pages":[{"id":"home","name":"首页","sections":[{"id":"section","name":"汇总","columns":1,"widgets":[
				    {"id":"total","name":"订单数","kind":"FUNCTION","source":"","fields":[],"text":"",
				     "refId":"%s","version":1,"bindings":{"rows":"$set.orders"},"resultVariable":"answer"}]}]}]}
				"""
			.formatted(type, set, count);
		String app = ROOT + "/"
				+ call(ROOT + "/create", draft(0, definition.replace("NUMBER", "STRING"))).at("/summary/id").asString();
		http(context, app + "/publish", version(1), 422);
		call(app + "/update", draft(1, definition));
		call(app + "/publish", version(2));
		String input = """
				{"release":1,"version":3,"widgetId":"total","objectId":"","objectSets":{"orders":{
				    "page":1,"pageSize":20,"sort":"","descending":false,"search":"","filters":[],
				    "expression":[{"operator":"MATCH","search":"second","filters":[]},
				                  {"operator":"MATCH","search":"","filters":[]},
				                  {"operator":"INTERSECT","search":"","filters":[]}]}}}
				""";
		assertThat(call(app + "/function", input).get("value").asString()).isEqualTo("1");
		http(context, app + "/function", input.replace("second", ""), 422);
		http(context, app + "/function", input.replace("INTERSECT", "UNION"), 422);
		http(context, "/api/object/set/" + set + "/delete", version(1), 409);
		call(app + "/delete", version(3));
		http(context, "/api/object/set/" + set + "/delete", version(1), 200);
	}

	/**
	 * @param type 集合固定的对象类型
	 * @param grouped 是否按单号分组
	 * @return 发布版接受同一对象集合参数的函数标识
	 */
	private String setFunction(String type, boolean grouped) {
		String extra = grouped ? """
				,{"kind":"STRING","value":"number"},{"kind":"STRING","value":"COUNT"},{"kind":"STRING","value":""}
				""" : "";
		String operator = grouped ? "SET_AGGREGATE_2D" : "SET_COUNT";
		String function = call("/api/logic/function/create", """
				{"version":0,"definition":{"code":"Workshop%1$s","name":"订单集合%1$s","description":"",
				"inputs":[{"name":"rows","type":"OBJECT_SET","typeId":"%2$s","description":""}],
				"blocks":[{"name":"result","operator":"%1$s","arguments":[{"kind":"REF","value":"rows"}%3$s]}],
				"outputType":"%4$s","tests":[]}}
				""".formatted(operator, type, extra, grouped ? "AGGREGATION_2D" : "NUMBER")).at("/summary/id")
			.asString();
		call("/api/logic/function/" + function + "/publish", version(1));
		return function;
	}

	/** 集合运算必须发生在分页之前，表达式中的字段沿用对象查询权限。 */
	private void verifySets(String type) {
		String path = "/api/object/instance/" + type + "/query";
		String query = """
				{"page":1,"pageSize":1,"sort":"number","descending":false,"filters":[],"search":"","expression":[
				{"operator":"MATCH","search":"original","filters":[]},
				{"operator":"MATCH","search":"second","filters":[]},
				{"operator":"UNION","search":"","filters":[]}]}
				""";
		var combined = call(path, query);
		assertThat(combined.get("total").asInt()).isEqualTo(2);
		assertThat(combined.get("items").size()).isEqualTo(1);
		assertThat(call(path, query.replace("UNION", "INTERSECT")).get("total").asInt()).isZero();
		assertThat(call(path, query.replace("UNION", "SUBTRACT")).at("/items/0/properties/number").asString())
			.isEqualTo("original");
		http(context, path, query.replace("UNION", "MATCH"), 422);
		String invalidFilter = """
				{"property":"unavailable","operator":"EQ","value":"test"}
				""";
		http(context, path, query.replace("\"search\":\"second\",\"filters\":[]",
				"\"search\":\"\",\"filters\":[" + invalidFilter + "]"), 422);
	}

	/** 在真实授权范围中验证多选空集、集合内检索、透视聚合及隐藏字段限制。 */
	private void verifyAnalysis(String type, String id) {
		String base = "/api/object/instance/" + type;
		String query = """
				{"page":1,"pageSize":1,"sort":"","descending":false,"filters":[],"search":"","expression":[
				{"operator":"MATCH","ids":[],"search":"","filters":[]}]}
				""";
		assertThat(call(base + "/query", query).get("total").asInt()).isZero();
		String one = query.replace("\"ids\":[]", "\"ids\":[\"" + id + "\"]");
		assertThat(call(base + "/query", one).at("/items/0/id").asString()).isEqualTo(id);
		assertThat(
				call(base + "/query", one.replace("\"sort\"", "\"keyword\":\"second\",\"sort\"")).get("total").asInt())
			.isZero();
		String request = """
				{"query":%s,"dimensions":["client"],"operator":"COUNT","measure":""}
				""".formatted(query.replace("\"ids\":[],", ""));
		String path = base + "/aggregate";
		assertThat(call(path, request).at("/0/value").asString()).isEqualTo("2");
		assertThat(call(path, request.replace("[\"client\"]", "[\"client\",\"number\"]")).size()).isEqualTo(2);
		http(context, path, request.replace("client", "unknown"), 422);
		verifyLinkedFilters(type, base);
		verifyTimeWindow(type, base);
		String sum = request.replace("COUNT", "SUM")
			.replace("\"measure\":\"\"", "\"measure\":\"client\"")
			.replace("[\"client\"]", "[\"number\"]");
		http(context, path, sum, 422);
		db.execute(
				"""
						update ont_object_type set definition=jsonb_set(definition,'{properties,1,type}','"DECIMAL"') where id=?::uuid
						""",
				type);
		db.execute(
				"""
						update ont_object_instance set properties=jsonb_set(properties,'{client}','"12.30"') where type_id=?::uuid
						""",
				type);
		for (String op : List.of("SUM", "AVG", "MIN", "MAX")) {
			var groups = call(path, sum.replace("SUM", op));
			assertThat(groups.at("/0/value").asString()).isEqualTo("12.3");
		}
		db.execute(
				"""
						update ont_object_type set definition=jsonb_set(definition,'{properties,1,display}','"HIDDEN"') where id=?::uuid
						""",
				type);
		http(context, path, sum, 422);
		http(context, path, request, 422);
		db.execute(
				"""
						update ont_object_type set definition=jsonb_set(jsonb_set(definition,'{properties,1,type}','"STRING"'),'{properties,1,display}','"TEXT"') where id=?::uuid
						""",
				type);
		db.execute("update ont_object_instance set properties=properties-'client' where type_id=?::uuid", type);
	}

	/**
	 * 明细和聚合同时应用多选及日期边界，空数组及不可见条件不能进入查询。
	 * @param type 订单对象类型标识
	 * @param base 对象查询路径
	 */
	private void verifyLinkedFilters(String type, String base) {
		db.execute(
				"""
						update ont_object_type set definition=jsonb_set(definition,'{properties,1,type}','"DATE"') where id=?::uuid
						""",
				type);
		db.execute("""
				update ont_object_instance set properties=jsonb_set(properties,'{client}',
				case when properties->>'number'='original' then '"2026-01-01"'::jsonb else '"2026-01-02"'::jsonb end)
				where type_id=?::uuid
				""", type);
		String query = """
				{"page":1,"pageSize":1,"sort":"","descending":false,"search":"","filters":[
				{"property":"client","operator":"GTE","value":"2026-01-01"},
				{"property":"client","operator":"LTE","value":"2026-01-02"},
				{"property":"number","operator":"IN","value":"","values":["original","second"]}]}
				""";
		assertThat(call(base + "/query", query).get("total").asInt()).isEqualTo(2);
		String subset = query.replace("original", "unknown");
		assertThat(call(base + "/query", subset).at("/items/0/properties/number").asString()).isEqualTo("second");
		String analysis = """
				{"query":%s,"dimensions":["number"],"operator":"COUNT","measure":""}
				""".formatted(subset);
		assertThat(call(base + "/aggregate", analysis).at("/0/keys/0").asString()).isEqualTo("second");
		assertThat(call(base + "/query", subset.replace("2026-01-02", "2026-01-01")).get("total").asInt()).isZero();
		http(context, base + "/query", query.replace("number", "client"), 422);
		http(context, base + "/query", query.replace("number", "hidden"), 422);
		http(context, base + "/query", query.replace("\"IN\"", "\"EQ\""), 422);
		http(context, base + "/query", query.replace("\"original\",\"second\"", ""), 400);
	}

	/**
	 * 纽约回拨当天两个本地 01:30 相隔一小时，明细及图表按带偏移的绝对时间筛选。
	 * @param type 订单类型
	 * @param base 对象查询入口
	 */
	private void verifyTimeWindow(String type, String base) {
		db.execute("""
				update ont_object_type set definition=jsonb_set(definition,'{properties,1,type}','"DATETIME"')
				where id=?::uuid
				""", type);
		db.execute("""
				update ont_object_instance set properties=jsonb_set(properties,'{client}',
				case when properties->>'number'='original' then '"2026-11-01T05:30:00.123Z"'::jsonb
				else '"2026-11-01T06:30:00.123Z"'::jsonb end) where type_id=?::uuid
				""", type);
		String range = """
				{"page":1,"pageSize":10,"sort":"","descending":false,"search":"","filters":[
				{"property":"client","operator":"GTE","value":"2026-11-01T01:30:00.123-04:00"},
				{"property":"client","operator":"LTE","value":"2026-11-01T01:30:00.123-05:00"}]}
				""";
		assertThat(call(base + "/query", range).get("total").asInt()).isEqualTo(2);
		String earlier = range.replace(".123-05:00", ".122-05:00");
		assertThat(call(base + "/query", earlier).get("total").asInt()).isOne();
		String analysis = """
				{"query":%s,"dimensions":["number"],"operator":"COUNT","measure":""}
				""".formatted(earlier);
		var items = call(base + "/aggregate", analysis);
		assertThat(items.size()).isOne();
		assertThat(items.at("/0/keys/0").asString()).isEqualTo("original");
	}

	/** 给另一个账户菜单和运行权限仍不能读取所有者的数据，撤权后直接请求被拒绝。 */
	private void verifyAccess(AuthenticatedIdentity actor, String path) {
		var other = new AuthenticatedIdentity(actor.issuer(), "selected", "selected");
		context.getBean(IdentityDirectoryService.class).syncVerifiedIdentity(other);
		var role = context.getBean(RoleManagementService.class)
			.createRole("application_reader", "应用用户", true, BusinessWriteFixtures.metadata());
		var permissions = context.getBean(RolePermissionService.class);
		permissions.grantRolePermissions(role.id(), List.of("workshop:app:read", "workshop:app:run"),
				BusinessWriteFixtures.metadata());
		context.getBean(RoleMemberService.class)
			.assignRoleMembers(role.id(), actor.issuer(), List.of(other.subject()), BusinessWriteFixtures.metadata());
		login.accept(other.subject());
		assertThat(call(ROOT + "/list", null).get("total").asInt()).isZero();
		http(context, path + "/run", null, 404);
		http(context, path + "/detail", null, 404);
		http(context, path + "/publish", version(7), 403);
		permissions.revokeRolePermissions(role.id(), List.of("workshop:app:run"), BusinessWriteFixtures.metadata());
		http(context, path + "/run", null, 403);
		login.accept(actor.subject());
	}

	/**
	 * @return 业务响应
	 */
	private JsonNode call(String path, String body) {
		return JSON.readTree(http(context, path, body, 200)).get("data");
	}

	/**
	 * @return 函数组件调用，参数值由服务器读取
	 */
	private String execution(int release, int version, String object) {
		return JSON.writeValueAsString(
				Map.of("release", release, "version", version, "widgetId", "title", "objectId", object));
	}

	/**
	 * @return 版本命令
	 */
	private String version(int number) {
		return JSON.writeValueAsString(Map.of("version", number));
	}

	/**
	 * @return 草稿命令
	 */
	private String draft(int number, String body) {
		return JSON.writeValueAsString(Map.of("version", number, "definition", JSON.readTree(body)));
	}

}
