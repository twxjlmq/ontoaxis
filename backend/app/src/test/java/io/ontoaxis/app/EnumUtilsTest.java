package io.ontoaxis.app;

import io.ontoaxis.core.SupportLabelValueDescription;
import io.ontoaxis.platform.enums.EnumUtils;
import io.ontoaxis.platform.enums.MenuType;
import io.ontoaxis.platform.vo.ValueLabelDescriptionVO;
import io.ontoaxis.platform.vo.ValueLabelVO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证通用选项转换保留值类型、声明顺序及展示信息，返回列表不可修改。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class EnumUtilsTest {

	@Test
	void convertsMenuValuesAndDescriptionsInDeclarationOrder() {
		assertThat(EnumUtils.toValueLabelList(MenuType.class)).containsExactly(new ValueLabelVO<>("APPLICATION", "应用"),
				new ValueLabelVO<>("DIRECTORY", "目录"), new ValueLabelVO<>("PAGE", "页面"));
		assertThat(EnumUtils.toValueLabelDescriptionList(MenuType.class))
			.containsExactlyElementsOf(java.util.Arrays.stream(MenuType.values())
				.map(type -> new ValueLabelDescriptionVO<>(type.getValue(), type.getLabel(), type.getDescription()))
				.toList());
	}

	@Test
	void preservesNumericValuesInsteadOfEnumNameOrOrdinal() {
		assertThat(EnumUtils.toValueLabelList(NumericOption.class)).containsExactly(new ValueLabelVO<>(42, "数字选项"));
		assertThat(EnumUtils.toValueLabelDescriptionList(NumericOption.class))
			.containsExactly(new ValueLabelDescriptionVO<>(42, "数字选项", "稳定编码"));
		assertThat(new ValueLabelVO<>("business-id", "业务候选").value()).isEqualTo("business-id");
	}

	@Test
	void rejectsNullAndReturnsImmutableLists() {
		assertThatThrownBy(() -> EnumUtils.toValueLabelList(null)).isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> EnumUtils.toValueLabelDescriptionList(null)).isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> EnumUtils.toValueLabelList(MenuType.class).clear())
			.isInstanceOf(UnsupportedOperationException.class);
		assertThatThrownBy(() -> EnumUtils.toValueLabelDescriptionList(MenuType.class).clear())
			.isInstanceOf(UnsupportedOperationException.class);
	}

	/**
	 * 提供不同于名称和序号的数字编码，用于验证泛型类型没有丢失。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	enum NumericOption implements SupportLabelValueDescription<Integer> {

		ITEM;

		@Override
		public Integer getValue() {
			return 42;
		}

		@Override
		public String getLabel() {
			return "数字选项";
		}

		@Override
		public String getDescription() {
			return "稳定编码";
		}

	}

}
