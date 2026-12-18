package io.ontoaxis.app;

import java.util.List;

import jakarta.validation.UnexpectedTypeException;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotNull;

import io.ontoaxis.core.enums.MenuType;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.basic.vo.SaveMenuVO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 通过真实Bean Validation验证可复用枚举约束及菜单HTTP对象的输入边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class EnumValueValidationTest {

	/** 所有常量名有效，大小写、空白、ordinal和未知操作类型均不自动修正。 */
	@Test
	void validatesMenuEnumNamesStrictly() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var validator = factory.getValidator();
			for (MenuType type : MenuType.values()) {
				assertThat(validator.validate(new TextValue(type.name()))).isEmpty();
				assertThat(validator
					.validate(new SaveMenuVO(null, type.name(), "菜单", "Menu", 0, true, null, null, List.of())))
					.isEmpty();
			}
			for (String value : List.of("", " ", "application", " APPLICATION", "PAGE ", "0", "ENTRY", "BUTTON")) {
				assertThat(validator.validate(new TextValue(value))).hasSize(1);
				assertThat(
						validator.validate(new SaveMenuVO(null, value, "菜单", "Menu", 0, true, null, null, List.of())))
					.extracting(violation -> violation.getPropertyPath().toString())
					.contains("menuType");
			}
		}
	}

	/** null是否允许由必填约束单独决定，不重复实现NotNull。 */
	@Test
	void leavesNullHandlingToRequiredConstraints() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			assertThat(factory.getValidator().validate(new TextValue(null))).isEmpty();
			assertThat(factory.getValidator().validate(new RequiredValue(null))).hasSize(1);
		}
	}

	/** 枚举对象必须来自指定枚举类，同名常量也不能跨类型混用。 */
	@Test
	void validatesTypedEnumAndRejectsAnotherEnumClass() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			assertThat(factory.getValidator().validate(new TypedValue(MenuType.PAGE))).isEmpty();
			assertThat(factory.getValidator().validate(new OtherValue(OtherType.PAGE))).hasSize(1);
		}
	}

	/** 集合元素也可复用约束，程序员标注到不支持的字段类型则明确报告配置错误。 */
	@Test
	void validatesContainerElementsAndRejectsUnsupportedFieldType() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			assertThat(factory.getValidator().validate(new Values(List.of("PAGE", "BUTTON")))).hasSize(1);
			assertThatThrownBy(() -> factory.getValidator().validate(new UnsupportedValue(List.of(0))))
				.isInstanceOf(UnexpectedTypeException.class);
		}
	}

	/** 已实现的SupportValue按稳定编码验证；数字编码不等于ordinal，也不隐式转换字符串。 */
	@Test
	void usesDeclaredValuesForCustomEnums() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			assertThat(factory.getValidator().validate(new NumericValue(1))).isEmpty();
			assertThat(factory.getValidator().validate(new NumericValue(0))).hasSize(1);
			assertThat(factory.getValidator().validate(new NumericText("1"))).hasSize(1);
		}
	}

	/**
	 * 枚举约束的独立输入样本。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record TextValue(@EnumValue(enumClass = MenuType.class) String value) {
	}

	/**
	 * 枚举约束的独立输入样本。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record RequiredValue(@NotNull @EnumValue(enumClass = MenuType.class) String value) {
	}

	/**
	 * 枚举约束的独立输入样本。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record TypedValue(@EnumValue(enumClass = MenuType.class) MenuType value) {
	}

	/**
	 * 枚举约束的独立输入样本。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record OtherValue(@EnumValue(enumClass = MenuType.class) OtherType value) {
	}

	/**
	 * 枚举约束的独立输入样本。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record Values(List<@EnumValue(enumClass = MenuType.class) String> values) {
	}

	/**
	 * 枚举约束的独立输入样本。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record UnsupportedValue(@EnumValue(enumClass = MenuType.class) Object value) {
	}

	/**
	 * 枚举约束的独立输入样本。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	enum OtherType {

		PAGE

	}

	/**
	 * 自定义数字编码输入。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record NumericValue(@EnumValue(enumClass = NumericType.class) Integer value) {
	}

	/**
	 * 数字字符串不得自动转换为数字编码。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record NumericText(@EnumValue(enumClass = NumericType.class) String value) {
	}

	/**
	 * 复用核心值契约的测试枚举，声明值不同于ordinal。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	enum NumericType implements io.ontoaxis.core.SupportValue<Integer> {

		CREATE(1), DELETE(2);

		private final int value;

		/**
		 * @param value 稳定业务编码
		 */
		NumericType(int value) {
			this.value = value;
		}

		@Override
		public Integer getValue() {
			return this.value;
		}

	}

}
