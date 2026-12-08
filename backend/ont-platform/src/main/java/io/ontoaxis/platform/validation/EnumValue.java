package io.ontoaxis.platform.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * 校验字段值是否属于指定枚举类，支持字符串、数字和枚举字段。
 * <p>
 * 实现SupportValue的枚举按getValue匹配，其余枚举按name匹配；严格比较，不转换大小写、空白或数字类型，不使用ordinal。null交由NotNull/NotBlank负责；
 * 仅校验值范围，不校验菜单层级等业务组合规则。实现见{@link EnumValueValidator}。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Documented
@Constraint(validatedBy = EnumValueValidator.class)
@Target({ ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT,
		ElementType.TYPE_USE, ElementType.ANNOTATION_TYPE })
@Retention(RetentionPolicy.RUNTIME)
public @interface EnumValue {

	/**
	 * @return 允许值的唯一枚举定义，值来自SupportValue或常量名称
	 */
	Class<? extends Enum<?>> enumClass();

	/**
	 * @return 校验失败时的公开提示
	 */
	String message() default "必须为指定枚举的有效值";

	/**
	 * @return Jakarta Bean Validation校验分组
	 */
	Class<?>[] groups() default {};

	/**
	 * @return Jakarta Bean Validation附加负载
	 */
	Class<? extends Payload>[] payload() default {};

}
