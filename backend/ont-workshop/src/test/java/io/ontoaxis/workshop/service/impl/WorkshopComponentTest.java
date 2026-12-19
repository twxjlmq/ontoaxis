package io.ontoaxis.workshop.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.dto.WorkshopButtonDTO;
import io.ontoaxis.workshop.dto.WorkshopControlDTO;
import io.ontoaxis.workshop.dto.WorkshopDateTimeDTO;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopEventDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerDTO;
import io.ontoaxis.workshop.dto.WorkshopLayerFunctionDTO;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.ontoaxis.workshop.dto.WorkshopSeriesDTO;
import io.ontoaxis.workshop.dto.WorkshopTransformDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.security.WorkshopAccess;
import io.ontoaxis.workshop.service.AgentReader;
import io.ontoaxis.workshop.vo.WorkshopDefinitionVO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 组件专用配置和对象集合依赖校验，区分可保存草稿和可发布应用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WorkshopComponentTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "所有人");

	private final ObjectEventFeed feed = mock(ObjectEventFeed.class);

	private final FunctionRegistry functions = mock(FunctionRegistry.class);

	private final AgentReader agents = mock(AgentReader.class);

	private final WorkshopBindingService bindings = new WorkshopBindingService(feed, mock(WorkshopAccess.class),
			functions, mock(ActionExecutionService.class), mock(io.ontoaxis.object.service.SavedObjectSetReader.class),
			agents);

	private final WorkshopEventDTO jump = new WorkshopEventDTO("NAVIGATE", "home", "", "");

	/** 助手变量可来自普通文本输入，结果只能写入可写且未作为本次输入的文本。 */
	@Test
	void validatesAgentBindings() {
		when(agents.inputs(actor, "chat", 2)).thenReturn(Map.of("key", "", "matches", "type"));
		publish(application(agent("matches", "$output.orders", "blank")));
		reject(application(agent("matches", "$output.selected", ""), selection("pick", "orders", "selected")));
		publish(application(control("TEXT_INPUT", "status", List.of()), agent("key", "$var.status", "blank")));
		for (var widget : List.of(agent("matches", "$var.status", ""), agent("matches", "$output.combined", ""),
				agent("matches", "$output.other", ""), agent("hidden", "$output.orders", ""),
				agent("key", "$output.orders", ""), agent("hidden", "$var.status", ""), agent("key", "$var.count", ""),
				agent("key", "$var.orders", ""), agent("key", "$var.status", "count"),
				agent("key", "$var.status", "status"), agent("key", "raw", "blank"))) {
			assertThatThrownBy(() -> publish(application(widget))).isInstanceOf(BusinessException.class);
		}
	}

	/**
	 * 助手输出联动到函数时，成员为空仍须显式提交空集合，不能省略成员约束。
	 */
	@Test
	void requiresAgentSelectionInFunctionArguments() {
		var app = application(agent("matches", "$output.orders", ""));
		var bindings = Map.of("input", "$set.orders");
		for (List<String> ids : List.of(List.<String>of(), List.of("first"))) {
			var step = new ObjectSetStepDTO(ObjectSetOperator.MATCH, "", List.of(), ids);
			var query = new ObjectQueryDTO("", List.of(), "", false, 1, 20, List.of(step), "");
			assertThat(WorkshopSetQueries.resolve(app, bindings, Map.of("orders", query), v -> null))
				.containsEntry("input", query);
		}
		var unbounded = new ObjectQueryDTO("", List.of(), "", false, 1, 20);
		assertThatThrownBy(() -> WorkshopSetQueries.resolve(app, bindings, Map.of("orders", unbounded), v -> null))
			.isInstanceOf(BusinessException.class);
	}

	/**
	 * @param name 助手变量名
	 * @param value 应用变量引用
	 * @param output 接收文本结果的变量
	 * @return 固定发布版本并配置回答后导航事件的助手组件
	 */
	private WorkshopWidgetDTO agent(String name, String value, String output) {
		return new WorkshopWidgetDTO("help", "助手", "AGENT", "", List.of(), "", "chat", 2, Map.of(name, value),
				List.of(jump), null, List.of(), null, "", output);
	}

	/** 覆盖所有标量控件和组内独立事件，两种序列化路径都保留配置。 */
	@Test
	void retainsWidgetSettings() {
		var draft = application(control("DROPDOWN", "status", List.of("待办", "完成")),
				control("DATE_PICKER", "date", List.of()), control("TEXT_INPUT", "status", List.of()),
				control("NUMBER_INPUT", "count", List.of()), control("CHECKBOX", "flag", List.of()),
				group("flag", List.of(jump)), selection("choose", "orders", "selected"),
				chart("PIVOT", "TABLE", "SUM", "price", "status", "year"));
		publish(draft);
		var mapper = new JsonMapper();
		String json = mapper.writeValueAsString(WorkshopDefinitionVO.from(draft));
		assertThat(mapper.readValue(json, WorkshopDefinitionVO.class).toDTO()).isEqualTo(draft);
		assertThat(mapper.readValue(json, WorkshopDefinitionDTO.class)).isEqualTo(draft);
	}

	/** 可写变量不能越过函数的固定入参约束，输入类型和枚举值均需匹配。 */
	@Test
	void protectsInputVariables() {
		for (var widget : List.of(control("DROPDOWN", "status", List.of("新建", "新建 ")),
				control("DATE_PICKER", "flag", List.of()), control("CHECKBOX", "derived", List.of()),
				control("NUMBER_INPUT", "count", List.of("1")), control("TEXT_INPUT", "missing", List.of()),
				group("status", List.of(jump)),
				group("", List.of(new WorkshopEventDTO("NAVIGATE", "missing", "", ""))))) {
			reject(application(widget));
		}
		var function = new WorkshopWidgetDTO("fn", "计算", "FUNCTION", "", List.of(), "", "id", 1,
				Map.of("key", "$var.status"));
		reject(application(function, control("TEXT_INPUT", "status", List.of())));
	}

	/** 组、下拉、选择器、图表尚未配置完成时只允许保存草稿。 */
	@Test
	void permitsIncompleteDraftOnly() {
		for (var widget : List.of(group("", List.of()), control("DROPDOWN", "status", List.of()),
				selection("choose", "orders", ""), chart("XY", "AREA", "AVG", "", "year"))) {
			var draft = application(widget);
			WorkshopDefinitionValidator.validate(draft);
			assertThatThrownBy(() -> publish(draft)).isInstanceOf(BusinessException.class);
		}
	}

	/** 多选不能跨类型、共享输出或产生跨组件及集合转换的间接环。 */
	@Test
	void preventsSelectionCycles() {
		reject(application(selection("first", "orders", "orders")));
		reject(application(selection("first", "orders", "other")));
		reject(application(selection("first", "orders", "combined")));
		reject(application(selection("first", "combined", "selected")));
		reject(application(selection("first", "orders", "selected"), selection("second", "orders", "selected")));
		reject(application(selection("first", "orders", "selected"), selection("second", "selected", "orders")));
	}

	/** 发布前验证维度及度量属性均在授权类型内，数值聚合不接受普通文本。 */
	@Test
	void checksVisibleNumericMeasures() {
		for (String display : List.of("BAR", "LINE", "AREA"))
			publish(application(chart("XY", display, "COUNT", "", "year")));
		for (String display : List.of("PIE", "DONUT"))
			publish(application(chart("PIE", display, "AVG", "price", "status")));
		for (var invalid : List.of(chart("PIVOT", "TABLE", "SUM", "status", "year"),
				chart("PIE", "DONUT", "MAX", "hidden", "year"), chart("XY", "LINE", "MIN", "price", "hidden"))) {
			var draft = application(invalid);
			WorkshopDefinitionValidator.validate(draft);
			assertThatThrownBy(() -> publish(draft)).isInstanceOf(BusinessException.class);
		}
		reject(application(chart("PIVOT", "PIE", "COUNT", "", "year")));
		reject(application(chart("PIE", "PIE", "COUNT", "price", "year")));
		publish(application(chart("XY", "LINE", "COUNT", "", "year", "status")));
		reject(application(chart("XY", "LINE", "COUNT", "", "year", "status", "day")));
		reject(application(chart("PIE", "PIE", "COUNT", "", "year", "status")));
	}

	/**
	 * 覆盖选项来源、数组赋值与重置、日期范围和图表跨组件筛选的快照往返。
	 */
	@Test
	void retainsAdvancedSettings() {
		var range = dateRange("date", "end", "day");
		var selector = dropdown("options", null, null, "selected");
		var chart = xy("orders", "selected", List.of("year"), new WorkshopSeriesDTO("SUM", "price"));
		var draft = application(range, selector, chart);
		publish(draft);
		var mapper = new JsonMapper();
		String json = mapper.writeValueAsString(WorkshopDefinitionVO.from(draft));
		assertThat(mapper.readValue(json, WorkshopDefinitionVO.class).toDTO()).isEqualTo(draft);
		assertThat(mapper.readValue(json, WorkshopDefinitionDTO.class)).isEqualTo(draft);
		publish(application(dropdown(null, "orders", "status", "selected"),
				xy("orders", "selected", List.of("year", "status"))));
	}

	/**
	 * 内部引用在保存时检查，外部可见性、日期初始值和必填内容在发布时检查。
	 */
	@Test
	void verifiesRangeAndOptionBindings() {
		reject(application(dateRange("date", "date", "day")));
		reject(application(dateRange("date", "flag", "day")));
		reject(application(dropdown("picked", null, null, null)));
		reject(application(dropdown("flag", null, null, null)));
		reject(application(dropdown("options", "orders", "status", null)));
		reject(application(new WorkshopWidgetDTO("fn", "计算", "FUNCTION", "", List.of(), "", "id", 1,
				Map.of("key", "$var.options"))));
		for (var invalid : List.of(dateRange("date", null, "day"), dateRange("end", "date", "day"),
				dateRange("date", "blank", "day"), dateRange("date", "end", "status"),
				dateRange("status", "end", "day"), dropdown(null, "orders", "hidden", null),
				dropdown(null, "orders", "price", null), dropdown(null, "orders", null, null))) {
			var draft = application(invalid);
			WorkshopDefinitionValidator.validate(draft);
			assertThatThrownBy(() -> publish(draft)).isInstanceOf(BusinessException.class);
		}
	}

	/**
	 * 选择器、图表与集合运算不能通过跨组件联动形成间接依赖环。
	 */
	@Test
	void rejectsCyclicFilters() {
		var reverse = new WorkshopControlDTO("options", "", List.of(), false, null, null, true, "picked", null, null,
				"INLINE", null, null, null);
		reject(application(dropdown("options", null, null, null), new WorkshopWidgetDTO("inverse", "反向选项", "DROPDOWN",
				"", List.of(), "", "", 0, Map.of(), List.of(), reverse, List.of(), null, "")));
		reject(application(dropdown(null, "combined", "status", "orders")));
		reject(application(xy("combined", "selected", List.of("status"))));
		reject(application(xy("orders", "other", List.of("year"))));
		reject(application(xy("orders", "selected", List.of("year")), dropdown(null, "selected", "status", "orders")));
		reject(application(xy("orders", "selected", List.of("year")), selection("choose", "selected", "orders")));
	}

	/**
	 * 显式多度量与按属性拆分系列互斥，附加度量和主度量使用相同权限及类型约束。
	 */
	@Test
	void checksExtraMeasures() {
		var sum = new WorkshopSeriesDTO("SUM", "price");
		reject(application(xy("orders", null, List.of("year", "status"), sum)));
		reject(application(xy("orders", null, List.of("year"), sum, sum)));
		reject(application(xy("orders", null, List.of("year"), new WorkshopSeriesDTO("COUNT", ""))));
		for (String field : List.of("hidden", "status", "")) {
			var draft = application(xy("orders", null, List.of("year"), new WorkshopSeriesDTO("SUM", field)));
			WorkshopDefinitionValidator.validate(draft);
			assertThatThrownBy(() -> publish(draft)).isInstanceOf(BusinessException.class);
		}
	}

	/**
	 * 验证附加图层可来自另一类型，坐标轴、筛选、日期时间显示可完整往返。
	 */
	@Test
	void retainsLayersAndDateTimeSettings() {
		var chart = layered(new WorkshopLayerDTO("物流", "other", List.of("year", "status"), "SUM", "cost", "LINE",
				"RIGHT", null, null));
		// 当地时钟读数变小，实际时间仍向前。
		var draft = application(chart, timestamp("before", "after", "moment", "America/New_York"));
		publish(draft);
		var mapper = new JsonMapper();
		String json = mapper.writeValueAsString(WorkshopDefinitionVO.from(draft));
		assertThat(mapper.readValue(json, WorkshopDefinitionVO.class).toDTO()).isEqualTo(draft);
		assertThat(mapper.readValue(json, WorkshopDefinitionDTO.class)).isEqualTo(draft);
	}

	/**
	 * 拒绝层间循环、目标类型错配和不可见属性，避免误用主图层可见性。
	 */
	@Test
	void checksLayerScopeAndDependencies() {
		reject(application(layered(
				new WorkshopLayerDTO("", "selected", List.of("year"), "COUNT", "", "LINE", "RIGHT", "orders", null))));
		reject(application(layered(
				new WorkshopLayerDTO("", "other", List.of("year"), "COUNT", "", "AREA", "LEFT", "selected", null))));
		reject(application(layered(
				new WorkshopLayerDTO("", "orders", List.of("year", "year"), "COUNT", "", "AREA", "LEFT", null, null))));
		reject(application(xy("orders", null, List.of("year"), new WorkshopSeriesDTO("SUM", "price", "LEFT"),
				new WorkshopSeriesDTO("SUM", "price", "RIGHT"))));
		var layer = new WorkshopLayerDTO("", "other", List.of("year"), "COUNT", "", "LINE", "LEFT", null, null);
		reject(application(layered(layer, layer, layer, layer)));
		for (var invalid : List.of(
				new WorkshopLayerDTO("", "other", List.of("status"), "COUNT", "", "LINE", "RIGHT", null, null),
				new WorkshopLayerDTO("", "other", List.of("year"), "SUM", "price", "LINE", "RIGHT", null, null),
				new WorkshopLayerDTO("", "other", List.of("year", "day"), "COUNT", "", "LINE", "RIGHT", null, null),
				new WorkshopLayerDTO("", "", List.of(), "COUNT", "", "LINE", "RIGHT", null, null))) {
			var draft = application(layered(invalid));
			WorkshopDefinitionValidator.validate(draft);
			assertThatThrownBy(() -> publish(draft)).isInstanceOf(BusinessException.class);
		}
	}

	/**
	 * 图层各自解析输入和输出签名，函数参数沿用静态变量保护与当前层的字段访问范围。
	 */
	@Test
	void validatesFunctionLayerInputs() {
		var fn = new WorkshopLayerFunctionDTO("trend", 2, Map.of("label", "$var.status", "amount", "$field.cost"));
		var layer = new WorkshopLayerDTO("", "other", List.of(), "COUNT", "", "SCATTER", "RIGHT", null, fn);
		var draft = application(layered(layer));
		when(functions.validateInputs(actor, "trend", 2, Set.of("label", "amount"), Map.of("label", "待办"), Map.of()))
			.thenReturn("AGGREGATION_3D", "NUMBER");
		publish(draft);
		assertThatThrownBy(() -> publish(draft)).isInstanceOf(BusinessException.class).hasMessageContaining("二维");
		reject(application(layered(layer), control("TEXT_INPUT", "status", List.of())));
		reject(application(
				layered(new WorkshopLayerDTO("", "other", List.of("year"), "COUNT", "", "LINE", "LEFT", null, fn))));
		reject(application(
				layered(new WorkshopLayerDTO("", "orders", List.of(), "COUNT", "", "LINE", "LEFT", "selected", fn))));
		var hidden = new WorkshopLayerDTO("", "orders", List.of(), "COUNT", "", "SCATTER", "LEFT", null, fn);
		assertThatThrownBy(() -> publish(application(layered(hidden)))).isInstanceOf(BusinessException.class)
			.hasMessageContaining("对象属性不可用");
	}

	/**
	 * 日期时间单选和区间都需要明确时区，比较时按时间点判断先后。
	 */
	@Test
	void validatesInstantRangesAndTimeZones() {
		publish(application(timestamp("before", null, "moment", "")));
		publish(application(timestamp("before", "after", "moment", "UTC")));
		reject(application(timestamp("before", null, "moment", "Unknown/Zone")));
		reject(application(timestamp("before", null, "moment", "+08:00")));
		for (var invalid : List.of(timestamp("after", "before", "moment", "UTC"),
				timestamp("before", "blank", "moment", "UTC"), timestamp("before", null, "day", "UTC"),
				timestamp("noOffset", null, "moment", "UTC"), timestamp("subMillis", null, "moment", "UTC"),
				timestamp("invalidTime", null, "moment", "UTC"))) {
			var draft = application(invalid);
			WorkshopDefinitionValidator.validate(draft);
			assertThatThrownBy(() -> publish(draft)).isInstanceOf(BusinessException.class);
		}
	}

	/**
	 * @param layers 主图层以外的附加图层
	 * @return 带双轴和筛选的 XY 图
	 */
	private WorkshopWidgetDTO layered(WorkshopLayerDTO... layers) {
		var analysis = new WorkshopAnalysisDTO("COUNT", "", "BAR", "selected",
				List.of(new WorkshopSeriesDTO("SUM", "price", "RIGHT")), "订单", "LEFT", "笔数", "金额", List.of(layers),
				null, null, null);
		return new WorkshopWidgetDTO("layers", "双轴", "XY", "orders", List.of("year"), "", "", 0, Map.of(),
				List.of(jump), null, List.of(), analysis, "");
	}

	/**
	 * @param start 单选或开始时间变量
	 * @param end 可选结束时间变量
	 * @param field 筛选属性
	 * @param zone 显示时区
	 * @return 日期时间控件
	 */
	private WorkshopWidgetDTO timestamp(String start, String end, String field, String zone) {
		var options = new WorkshopDateTimeDTO(zone, true, "MILLISECOND", false);
		var input = new WorkshopControlDTO(start, "", List.of(), false, end != null, end, null, null, null, null, null,
				"selected", field, options);
		return new WorkshopWidgetDTO("timestamp", "时间", "DATE_PICKER", "", List.of(), "", "", 0, Map.of(), List.of(),
				input, List.of(), null, "");
	}

	/**
	 * @param draft 按正式发布顺序先验证应用结构，再检查资源权限。
	 */
	private void publish(WorkshopDefinitionDTO draft) {
		WorkshopDefinitionValidator.validate(draft);
		when(feed.propertyTypes(actor, "type")).thenReturn(
				Map.of("year", "INTEGER", "price", "DECIMAL", "status", "STRING", "day", "DATE", "moment", "DATETIME"));
		when(feed.propertyTypes(actor, "other"))
			.thenReturn(Map.of("status", "STRING", "cost", "DECIMAL", "year", "INTEGER"));
		bindings.validate(actor, draft);
	}

	/**
	 * @param draft 结构或内部依赖非法的草稿
	 */
	private void reject(WorkshopDefinitionDTO draft) {
		assertThatThrownBy(() -> WorkshopDefinitionValidator.validate(draft)).isInstanceOf(BusinessException.class);
	}

	/**
	 * @return 含标量、基础集合、派生集合及不同类型的单页应用
	 */
	private WorkshopDefinitionDTO application(WorkshopWidgetDTO... widgets) {
		var variables = List.of(new WorkshopVariableDTO("status", "状态", "STRING", "", "待办"),
				new WorkshopVariableDTO("before", "回拨前", "STRING", "", "2026-11-01T01:59:59.999-04:00"),
				new WorkshopVariableDTO("after", "回拨后", "STRING", "", "2026-11-01T01:00-05:00"),
				new WorkshopVariableDTO("noOffset", "缺少偏移", "STRING", "", "2026-11-01T01:00"),
				new WorkshopVariableDTO("subMillis", "超过毫秒", "STRING", "", "2026-11-01T01:00:00.2222Z"),
				new WorkshopVariableDTO("invalidTime", "错误时间", "STRING", "", "2026-11-01T25:00Z"),
				new WorkshopVariableDTO("blank", "空日期", "STRING", "", ""),
				new WorkshopVariableDTO("date", "日期", "STRING", "", "2026-01-01"),
				new WorkshopVariableDTO("end", "结束", "STRING", "", "2026-01-10"),
				new WorkshopVariableDTO("picked", "已选", "STRING_ARRAY", "", ""),
				new WorkshopVariableDTO("options", "选项", "STRING_ARRAY", "", "", null, List.of("待办", "完成")),
				new WorkshopVariableDTO("count", "数量", "NUMBER", "", "1"),
				new WorkshopVariableDTO("flag", "开关", "BOOLEAN", "", "false"),
				new WorkshopVariableDTO("derived", "相反", "BOOLEAN", "", "",
						new WorkshopTransformDTO("NOT", "flag", "")),
				new WorkshopVariableDTO("orders", "订单", "OBJECT_SET", "type", ""),
				new WorkshopVariableDTO("selected", "选择", "OBJECT_SET", "type", ""),
				new WorkshopVariableDTO("other", "其他", "OBJECT_SET", "other", ""), new WorkshopVariableDTO("combined",
						"合并", "OBJECT_SET", "type", "", new WorkshopTransformDTO("UNION", "orders", "selected")));
		var section = new WorkshopSectionDTO("main", "分区", 1, List.of(widgets));
		return new WorkshopDefinitionDTO("工作台", "", variables,
				List.of(new WorkshopPageDTO("home", "首页", List.of(section))));
	}

	/**
	 * @return 绑定变量和变更事件的控件
	 */
	private WorkshopWidgetDTO control(String kind, String target, List<String> options) {
		var input = new WorkshopControlDTO(target, "输入", options, "TEXT_INPUT".equals(kind));
		return new WorkshopWidgetDTO(kind, "输入", kind, "", List.of(), "", "", 0, Map.of(), List.of(jump), input,
				List.of(), null, "");
	}

	/**
	 * @return 具有独立禁用条件的按钮组
	 */
	private WorkshopWidgetDTO group(String condition, List<WorkshopEventDTO> events) {
		var button = new WorkshopButtonDTO("查看", "PRIMARY", condition, events);
		return new WorkshopWidgetDTO("group", "操作", "BUTTON_GROUP", "", List.of(), "", "", 0, Map.of(), List.of(), null,
				List.of(button), null, "");
	}

	/**
	 * @return 同一类型对象集合间的选择器
	 */
	private WorkshopWidgetDTO selection(String id, String source, String output) {
		return new WorkshopWidgetDTO(id, "多选", "OBJECT_SELECTOR", source, List.of(), "", "", 0, Map.of(), List.of(jump),
				null, List.of(), null, output);
	}

	/**
	 * @return 通过指定属性聚合的分析组件
	 */
	private WorkshopWidgetDTO chart(String kind, String display, String operator, String measure, String... fields) {
		var analysis = new WorkshopAnalysisDTO(operator, measure, display);
		return new WorkshopWidgetDTO("analysis", "统计", kind, "orders", List.of(fields), "", "", 0, Map.of(), List.of(),
				null, List.of(), analysis, "");
	}

	/**
	 * @param start 开始变量
	 * @param end 结束变量
	 * @param property 联动筛选属性
	 * @return 日期范围控件
	 */
	private WorkshopWidgetDTO dateRange(String start, String end, String property) {
		var input = new WorkshopControlDTO(start, "", List.of(), false, true, end, null, null, null, null, null,
				"selected", property, null);
		return new WorkshopWidgetDTO("period", "区间", "DATE_PICKER", "", List.of(), "", "", 0, Map.of(), List.of(jump),
				input, List.of(), null, "");
	}

	/**
	 * @param array 动态数组
	 * @param source 选项集合
	 * @param field 选项属性
	 * @param target 目标集合
	 * @return 多选输入
	 */
	private WorkshopWidgetDTO dropdown(String array, String source, String field, String target) {
		var input = new WorkshopControlDTO("picked", "", List.of(), false, null, null, true, array, source, field,
				"INLINE", target, target == null ? null : "status", null);
		var set = new WorkshopEventDTO("SET", "picked", "options", "");
		var reset = new WorkshopEventDTO("RESET", "picked", "", "");
		return new WorkshopWidgetDTO("dropdown", "选择", "DROPDOWN", "", List.of(), "", "", 0, Map.of(),
				List.of(set, reset), input, List.of(), null, "");
	}

	/**
	 * @param source 统计来源
	 * @param target 联动目标
	 * @param dimensions 分组维度
	 * @param series 附加度量
	 * @return 带点击事件的 XY 图
	 */
	private WorkshopWidgetDTO xy(String source, String target, List<String> dimensions, WorkshopSeriesDTO... series) {
		var analysis = new WorkshopAnalysisDTO("COUNT", "", "LINE", target, List.of(series), null, null, null, null,
				null, null, null, null);
		return new WorkshopWidgetDTO("xy", "分组", "XY", source, dimensions, "", "", 0, Map.of(), List.of(jump), null,
				List.of(), analysis, "");
	}

}
