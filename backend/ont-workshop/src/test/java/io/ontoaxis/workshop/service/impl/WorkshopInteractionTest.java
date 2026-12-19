package io.ontoaxis.workshop.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopEventDTO;
import io.ontoaxis.workshop.dto.WorkshopLayoutDTO;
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

/**
 * 验证应用内部依赖、事件与布局的边界，覆盖历史配置和发布时的额外限制。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class WorkshopInteractionTest {

	private final WorkshopVariableDTO flag = new WorkshopVariableDTO("flag", "开关", "BOOLEAN", "", "false");

	private final WorkshopVariableDTO opposite = new WorkshopVariableDTO("opposite", "取反", "BOOLEAN", "", "",
			new WorkshopTransformDTO("NOT", "flag", ""));

	private final WorkshopVariableDTO text = new WorkshopVariableDTO("name", "名称", "STRING", "", "订单");

	/**
	 * 旧快照不需要补字段，重新序列化也不能凭空产生草稿差异。
	 */
	@Test
	void preservesLegacyConfiguration() {
		var mapper = new JsonMapper();
		var widget = new WorkshopWidgetDTO("old", "说明", "TEXT", "", List.of(), "说明", "", 0, Map.of());
		var original = definition(List.of(flag), new WorkshopSectionDTO("section", "分区", 1, List.of(widget)));
		String json = mapper.writeValueAsString(original);
		assertThat(json).doesNotContain("\"layout\"", "\"events\"", "\"transform\"");
		assertThat(mapper.readValue(json, WorkshopDefinitionDTO.class)).isEqualTo(original);
		assertThat(mapper.readValue(json, WorkshopDefinitionVO.class).toDTO()).isEqualTo(original);
	}

	/**
	 * 允许向后引用和跨页目标，事件顺序在页面快照和接口之间保持一致。
	 */
	@Test
	void retainsOrderedEventsAndForwardReferences() {
		var trigger = button(new WorkshopEventDTO("SET", "flag", "opposite", ""),
				new WorkshopEventDTO("NAVIGATE", "next", "", "flag"), new WorkshopEventDTO("OPEN", "drawer", "", ""),
				new WorkshopEventDTO("TOGGLE", "child", "", "opposite"));
		var home = new WorkshopPageDTO("home", "首页", List.of(new WorkshopSectionDTO("bar", "操作", 1, List.of(trigger))));
		var next = new WorkshopPageDTO("next", "详情",
				List.of(section("child", "drawer"), new WorkshopSectionDTO("drawer", "抽屉", 1, List.of(),
						new WorkshopLayoutDTO("", "DRAWER", 400, 0, "LEFT", false, false, "opposite", "flag"))));
		var original = new WorkshopDefinitionDTO("应用", "", List.of(opposite, flag), List.of(home, next));
		WorkshopDefinitionValidator.validate(original);
		var mapper = new JsonMapper();
		String json = mapper.writeValueAsString(WorkshopDefinitionVO.from(original));
		assertThat(mapper.readValue(json, WorkshopDefinitionVO.class).toDTO()).isEqualTo(original);
		assertThat(mapper.readValue(json, WorkshopDefinitionDTO.class)).isEqualTo(original);
	}

	/**
	 * 限定父子层级、状态变量和浮层位置。
	 */
	@Test
	void boundsNestingAndOverlayState() {
		var root = section("root", "");
		var a = section("a", "root");
		var b = section("b", "a");
		var c = section("c", "b");
		WorkshopDefinitionValidator.validate(definition(List.of(), root, a, b, c));
		reject(definition(List.of(), root, a, b, c, section("d", "c")));
		reject(definition(List.of(), a, section("root", "a")));
		reject(definition(List.of(), a));
		for (var layout : List.of(new WorkshopLayoutDTO("root", "MODAL", 0, 0, "LEFT", false, false, "", ""),
				new WorkshopLayoutDTO("", "DRAWER", 119, 0, "LEFT", false, false, "", ""),
				new WorkshopLayoutDTO("", "INLINE", 0, 1601, "LEFT", false, false, "", ""),
				new WorkshopLayoutDTO("", "INLINE", 0, 0, "LEFT", false, false, "name", ""),
				new WorkshopLayoutDTO("", "INLINE", 0, 0, "LEFT", true, false, "", "opposite"))) {
			reject(definition(List.of(flag, opposite, text), root,
					new WorkshopSectionDTO("s", "分区", 1, List.of(), layout)));
		}
	}

	/**
	 * 拒绝变量环、不兼容输入、派生结果与静态值混用。
	 */
	@Test
	void rejectsInvalidTransforms() {
		reject(definition(List.of(opposite, new WorkshopVariableDTO("flag", "循环", "BOOLEAN", "", "",
				new WorkshopTransformDTO("NOT", "opposite", "")))));
		reject(definition(List.of(opposite)));
		for (var transform : List.of(new WorkshopTransformDTO("ADD", "flag", "flag"),
				new WorkshopTransformDTO("UPPER", "name", "flag"), new WorkshopTransformDTO("NOT", "name", ""),
				new WorkshopTransformDTO("EQUALS", "flag", "name"))) {
			reject(definition(
					List.of(text, flag, new WorkshopVariableDTO("derived", "结果", "BOOLEAN", "", "", transform))));
		}
		reject(definition(List.of(flag, new WorkshopVariableDTO("derived", "结果", "BOOLEAN", "", "true",
				new WorkshopTransformDTO("NOT", "flag", "")))));
	}

	/**
	 * 共享子表达式按展开次数计数，最多十六个基础集合。
	 */
	@Test
	void countsSharedInputsOnEveryPath() {
		var variables = new ArrayList<WorkshopVariableDTO>();
		variables.add(new WorkshopVariableDTO("set0", "基础", "OBJECT_SET", "orders", ""));
		for (int i = 1; i <= 4; i++) {
			String previous = "set" + (i - 1);
			variables.add(new WorkshopVariableDTO("set" + i, "派生" + i, "OBJECT_SET", "orders", "",
					new WorkshopTransformDTO("UNION", previous, previous)));
		}
		WorkshopDefinitionValidator.validate(definition(variables));
		variables.add(new WorkshopVariableDTO("extra", "超限", "OBJECT_SET", "orders", "",
				new WorkshopTransformDTO("INTERSECT", "set4", "set0")));
		reject(definition(variables));
		variables.set(5, new WorkshopVariableDTO("extra", "跨类型", "OBJECT_SET", "other", "",
				new WorkshopTransformDTO("SUBTRACT", "set1", "set2")));
		reject(definition(variables));
	}

	/**
	 * 写入目标、条件、类型和分区必须与所选事件一致。
	 */
	@Test
	void rejectsInvalidEvents() {
		var vars = List.of(flag, opposite, text);
		for (var event : List.of(new WorkshopEventDTO("RESET", "opposite", "", ""),
				new WorkshopEventDTO("SET", "flag", "name", ""), new WorkshopEventDTO("RESET", "flag", "", "name"),
				new WorkshopEventDTO("RECOMPUTE", "flag", "", ""), new WorkshopEventDTO("OPEN", "fold", "", ""),
				new WorkshopEventDTO("NAVIGATE", "missing", "", ""),
				new WorkshopEventDTO("TOGGLE", "fold", "name", ""))) {
			reject(definition(vars, section("fold", "", button(event))));
		}
		var events = Collections.nCopies(21, new WorkshopEventDTO("RESET", "flag", "", ""));
		reject(definition(vars, section("fold", "", button(events.toArray(WorkshopEventDTO[]::new)))));
	}

	/**
	 * 函数依赖的静态值不能同时成为运行态值。
	 */
	@Test
	void restrictsFunctionInputs() {
		var vars = List.of(flag, opposite);
		reject(definition(vars, section("fold", "", function("opposite"))));
		var writer = new WorkshopWidgetDTO("writer", "写入", "FUNCTION", "", List.of(), "", "ref", 1, Map.of(), List.of(),
				null, List.of(), null, "", "flag");
		WorkshopDefinitionValidator.validate(definition(vars, section("fold", "", writer)));
		reject(definition(vars, section("fold", "", writer, function("flag"))));
		reject(definition(vars,
				section("fold", "", function("flag"), button(new WorkshopEventDTO("RESET", "flag", "", "")))));
		reject(definition(vars, new WorkshopSectionDTO("fold", "容器", 1, List.of(function("flag")),
				new WorkshopLayoutDTO("", "INLINE", 0, 0, "LEFT", true, false, "", "flag"))));
	}

	/**
	 * 空按钮可以作为草稿，但发布要求至少绑定一个事件。
	 */
	@Test
	void requiresButtonEventsAtPublication() {
		var actor = new AuthenticatedIdentity("issuer", "owner", "所有人");
		var bindings = new WorkshopBindingService(mock(ObjectEventFeed.class), mock(WorkshopAccess.class),
				mock(FunctionRegistry.class), mock(ActionExecutionService.class),
				mock(io.ontoaxis.object.service.SavedObjectSetReader.class),
				mock(io.ontoaxis.workshop.service.AgentReader.class));
		var draft = definition(List.of(), section("bar", "", button()));
		WorkshopDefinitionValidator.validate(draft);
		assertThatThrownBy(() -> bindings.validate(actor, draft)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("按钮");
		bindings.validate(actor,
				definition(List.of(), section("bar", "", button(new WorkshopEventDTO("NAVIGATE", "page", "", "")))));
	}

	/**
	 * @param variables 应用变量
	 * @param sections 同一页面下的分区
	 * @return 单页应用
	 */
	private WorkshopDefinitionDTO definition(List<WorkshopVariableDTO> variables, WorkshopSectionDTO... sections) {
		return new WorkshopDefinitionDTO("应用", "", variables,
				List.of(new WorkshopPageDTO("page", "首页", List.of(sections))));
	}

	/**
	 * @param id 分区标识
	 * @param parent 上级分区标识
	 * @param widgets 内容
	 * @return 普通折叠分区
	 */
	private WorkshopSectionDTO section(String id, String parent, WorkshopWidgetDTO... widgets) {
		return new WorkshopSectionDTO(id, "分区", 1, List.of(widgets),
				new WorkshopLayoutDTO(parent, "INLINE", 0, 0, "RIGHT", true, false, "", ""));
	}

	/**
	 * @param steps 点击时按序触发的步骤
	 * @return 按钮组件
	 */
	private WorkshopWidgetDTO button(WorkshopEventDTO... steps) {
		return new WorkshopWidgetDTO("button", "操作", "BUTTON", "", List.of(), "", "", 0, Map.of(), List.of(steps));
	}

	/**
	 * @param variable 绑定的变量标识
	 * @return 函数组件
	 */
	private WorkshopWidgetDTO function(String variable) {
		return new WorkshopWidgetDTO("logic", "计算", "FUNCTION", "", List.of(), "", "ref", 1,
				Map.of("key", "$var." + variable));
	}

	/**
	 * @param definition 应被拒绝的内部定义
	 */
	private void reject(WorkshopDefinitionDTO definition) {
		assertThatThrownBy(() -> WorkshopDefinitionValidator.validate(definition))
			.isInstanceOf(BusinessException.class);
	}

}
