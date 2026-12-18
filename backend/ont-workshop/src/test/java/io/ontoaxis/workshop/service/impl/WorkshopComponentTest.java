package io.ontoaxis.workshop.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.dto.WorkshopButtonDTO;
import io.ontoaxis.workshop.dto.WorkshopControlDTO;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopEventDTO;
import io.ontoaxis.workshop.dto.WorkshopPageDTO;
import io.ontoaxis.workshop.dto.WorkshopSectionDTO;
import io.ontoaxis.workshop.dto.WorkshopTransformDTO;
import io.ontoaxis.workshop.dto.WorkshopVariableDTO;
import io.ontoaxis.workshop.dto.WorkshopWidgetDTO;
import io.ontoaxis.workshop.security.WorkshopAccess;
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

	private final WorkshopBindingService bindings = new WorkshopBindingService(feed, mock(WorkshopAccess.class),
			mock(FunctionRegistry.class), mock(ActionExecutionService.class));

	private final WorkshopEventDTO jump = new WorkshopEventDTO("NAVIGATE", "home", "", "");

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
		reject(application(chart("XY", "LINE", "COUNT", "", "year", "status")));
	}

	/**
	 * @param draft 按正式发布顺序先验证应用结构，再检查资源权限。
	 */
	private void publish(WorkshopDefinitionDTO draft) {
		WorkshopDefinitionValidator.validate(draft);
		when(feed.propertyTypes(actor, "type"))
			.thenReturn(Map.of("year", "INTEGER", "price", "DECIMAL", "status", "STRING"));
		when(feed.propertyTypes(actor, "other")).thenReturn(Map.of("status", "STRING"));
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
				new WorkshopVariableDTO("date", "日期", "STRING", "", ""),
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

}
