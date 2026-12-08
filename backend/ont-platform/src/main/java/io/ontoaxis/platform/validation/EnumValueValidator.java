package io.ontoaxis.platform.validation;

import java.util.HashSet;
import java.util.Set;

import jakarta.validation.ConstraintDeclarationException;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.UnexpectedTypeException;

import io.ontoaxis.core.SupportValue;

/**
 * 初始化时收集枚举的稳定值，后续请求只读取不可变集合。
 * <p>
 * 复用{@link SupportValue}；普通枚举使用name。不反射调用任意方法、不保存全局缓存； 重复或空枚举值属于声明错误，不能静默放宽范围。
 * </p>
 *
 * @see EnumValue
 * @author 乌草坡
 * @since 0.1.0
 */
public final class EnumValueValidator implements ConstraintValidator<EnumValue, Object> {

	private Class<? extends Enum<?>> enumClass;

	private Set<Object> allowedValues;

	@Override
	public void initialize(EnumValue constraint) {
		this.enumClass = constraint.enumClass();
		Set<Object> values = new HashSet<>();
		for (Enum<?> constant : this.enumClass.getEnumConstants()) {
			Object value = constant instanceof SupportValue<?> supported ? supported.getValue() : constant.name();
			if (value == null || !values.add(value)) {
				throw new ConstraintDeclarationException("枚举值必须非空且唯一");
			}
			if (!(value instanceof String) && !(value instanceof Number)) {
				throw new ConstraintDeclarationException("枚举值必须为字符串或数字");
			}
		}
		this.allowedValues = Set.copyOf(values);
	}

	@Override
	public boolean isValid(Object value, ConstraintValidatorContext context) {
		if (value == null)
			return true;
		if (value instanceof Enum<?> enumValue)
			return enumValue.getDeclaringClass().equals(this.enumClass);
		if (value instanceof CharSequence text)
			return this.allowedValues.contains(text.toString());
		if (value instanceof Number)
			return this.allowedValues.contains(value);
		throw new UnexpectedTypeException("@EnumValue仅支持字符串、数字或枚举字段；集合约束请标注到元素上");
	}

}
