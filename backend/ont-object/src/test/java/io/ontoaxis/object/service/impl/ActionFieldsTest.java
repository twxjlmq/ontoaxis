package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 动作表单不得通过默认值、条件或额外参数绕过字段归属和类型校验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ActionFieldsTest {

	private final ActionFields fields = new ActionFields(
			new ObjectTypeDefinitionDTO("Order", "订单", "", "id", List.of("id"), "", 0,
					List.of(new ObjectPropertyDTO("id", "编号", "INTEGER", true, List.of(), "", 0, 0, "", "", "NUMBER",
							true, "ACTION", "", ""),
							new ObjectPropertyDTO("status", "状态", "ENUM", true, List.of("NEW", "SENT"), "NEW", 0, 0, "",
									"", "BADGE", true, "ACTION", "", ""),
							new ObjectPropertyDTO("note", "备注", "STRING", false, List.of(), "", 0, 0, "", "", "TEXT",
									true, "ACTION", "", ""),
							new ObjectPropertyDTO("internal", "内部", "STRING", false, List.of(), "", 0, 0, "", "",
									"HIDDEN", false, "ACTION", "", ""),
							new ObjectPropertyDTO("amount", "金额", "INTEGER", false, List.of(), "", 0, 0, "", "",
									"NUMBER", true, "DATASET", "amount", "")),
					"ACTIVE", "NORMAL", "订单", "lucide:boxes", "#2463EB", "", "", ""));

	/** 新建使用模型默认值并规范化主键，拒绝空键及额外参数。 */
	@Test
	void createsWithNormalizedKeyAndModelDefaults() {
		var create = action("CREATE", List.of("id"), Map.of(), "", "");
		fields.validate(create);
		assertThat(fields.patch(create, Map.of("id", "002")))
			.containsExactlyInAnyOrderEntriesOf(Map.of("id", "2", "status", "NEW"));
		assertThatThrownBy(() -> fields.patch(create, Map.of())).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> fields.patch(create, Map.of("id", "2", "amount", "1")))
			.isInstanceOf(BusinessException.class);
	}

	/** 状态迁移要求匹配旧状态，默认状态也要通过枚举校验。 */
	@Test
	void checksExpectedStateAndValues() {
		var edit = action("EDIT", List.of("status"), Map.of("status", "SENT"), "status", "NEW");
		fields.validate(edit);
		fields.checkCondition(edit, Map.of("status", "NEW"));
		assertThat(fields.patch(edit, Map.of())).containsEntry("status", "SENT");
		assertThatThrownBy(() -> fields.checkCondition(edit, Map.of("status", "SENT"))).hasMessageContaining("提交条件");
		assertThatThrownBy(() -> fields.patch(edit, Map.of("status", "UNKNOWN"))).hasMessageContaining("枚举");
		assertThatThrownBy(
				() -> fields.validate(action("EDIT", List.of("status"), Map.of("status", "UNKNOWN"), "", "")))
			.hasMessageContaining("枚举");
	}

	/** 仅允许修改具有动作归属的可见非主键属性。 */
	@Test
	void rejectsHiddenOrReadOnlyProperties() {
		for (var name : List.of("id", "internal", "amount", "missing"))
			assertThatThrownBy(() -> fields.validate(action("EDIT", List.of(name), Map.of(), "", "")))
				.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> fields.validate(action("EDIT", List.of("note"), Map.of(), "internal", "x")))
			.hasMessageContaining("提交条件");
	}

	/** 未提供的值保持不变，显式空值清除可选属性。 */
	@Test
	void distinguishesMissingFromExplicitClear() {
		var edit = action("EDIT", List.of("note"), Map.of(), "", "");
		fields.validate(edit);
		assertThat(fields.patch(edit, Map.of())).isEmpty();
		assertThat(fields.patch(edit, Map.of("note", ""))).containsKey("note");
		assertThat(fields.patch(edit, Map.of("note", "")).get("note")).isNull();
	}

	/** 固定目标状态不能被调用方通过参数改写。 */
	@Test
	void fixedTransition() {
		var send = action("EDIT", List.of(), Map.of("status", "SENT"), "status", "NEW");
		fields.validate(send);
		fields.checkCondition(send, Map.of("status", "NEW"));
		assertThat(fields.patch(send, Map.of())).containsEntry("status", "SENT");
		assertThatThrownBy(() -> fields.patch(send, Map.of("status", "NEW"))).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> fields.checkCondition(send, Map.of("status", "SENT")))
			.isInstanceOf(BusinessException.class);
	}

	private ActionDefinitionDTO action(String effect, List<String> parameters, Map<String, String> defaults,
			String field, String value) {
		return new ActionDefinitionDTO("OrderAction", "订单动作", "", "ACTIVE", "order", effect, "", parameters, List.of(),
				defaults, field, value, "");
	}

}
