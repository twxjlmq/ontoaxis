package io.ontoaxis.access.security.permission;

import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 只读取注解明确声明的具名参数及属性路径，不执行表达式、任意方法或字段猜测。
 * <p>
 * 允许 #request.id 和 #request.operations[].permissionCode；限制路径深度及展开数量。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class PermissionParameterResolver {

	private static final int MAX_VALUES = 500;

	/**
	 * 提取声明路径的值，集合展开后仍保留显式空值供调用端决定合法性。
	 * @param expression 受限参数路径
	 * @param method 实际入口方法
	 * @param arguments 与方法对应的绑定参数
	 * @return 有界结果，可能包含空值
	 */
	public List<Object> resolve(String expression, Method method, Object[] arguments) {
		if (expression == null || expression.length() > 256
				|| !expression.matches("#[A-Za-z_][A-Za-z0-9_]*(?:\\[\\])?(?:\\.[A-Za-z_][A-Za-z0-9_]*(?:\\[\\])?)*")) {
			throw invalid("参数路径不合法");
		}
		String[] segments = expression.substring(1).split("\\.");
		if (segments.length > 8 || method.getParameterCount() != arguments.length) {
			throw invalid("参数路径过深或实参与方法不匹配");
		}
		List<Object> values = new ArrayList<>();
		expand(values, parameter(segmentName(segments[0]), method, arguments), segments[0].endsWith("[]"));
		for (int index = 1; index < segments.length; index++) {
			List<Object> next = new ArrayList<>();
			String name = segmentName(segments[index]);
			for (Object value : values) {
				expand(next, value == null ? null : property(value, name), segments[index].endsWith("[]"));
			}
			values = next;
		}
		return values;
	}

	/**
	 * 将参数路径转换为单个非空字符串标识。
	 * @param expression 声明路径
	 * @param method 实际方法
	 * @param arguments 绑定实参
	 * @return 唯一字符串值
	 */
	public String stringValue(String expression, Method method, Object[] arguments) {
		List<Object> values = resolve(expression, method, arguments);
		if (values.size() != 1 || !(values.getFirst() instanceof String value) || value.isBlank()) {
			throw invalid("参数必须提供唯一非空字符串");
		}
		return (String) values.getFirst();
	}

	/**
	 * 读取唯一的 Java 参数名或显式 Web 参数别名，不依赖固定位置。
	 * @param name 声明名称
	 * @param method 实际方法
	 * @param arguments 绑定值
	 * @return 匹配值，可为空
	 */
	private Object parameter(String name, Method method, Object[] arguments) {
		Object result = null;
		boolean found = false;
		Parameter[] parameters = method.getParameters();
		for (int index = 0; index < parameters.length; index++) {
			Parameter parameter = parameters[index];
			PathVariable path = parameter.getAnnotation(PathVariable.class);
			RequestParam query = parameter.getAnnotation(RequestParam.class);
			boolean matches = parameter.isNamePresent() && parameter.getName().equals(name);
			matches |= path != null && name.equals(path.name().isEmpty() ? path.value() : path.name());
			matches |= query != null && name.equals(query.name().isEmpty() ? query.value() : query.name());
			if (matches) {
				if (found) {
					throw invalid("参数名称存在歧义");
				}
				found = true;
				result = arguments[index];
			}
		}
		if (!found) {
			throw invalid("方法未声明对应参数");
		}
		return result;
	}

	/**
	 * 通过明确的 record 访问器或 JavaBean getter 读取属性，不读取字段。
	 * @param target 已绑定对象
	 * @param name 显式属性名
	 * @return 属性值
	 */
	private Object property(Object target, String name) {
		if (name.equals("class") || name.equals("classLoader") || name.equals("declaringClass")) {
			throw invalid("禁止读取类型元数据");
		}
		try {
			if (target.getClass().isRecord()) {
				for (RecordComponent component : target.getClass().getRecordComponents()) {
					if (component.getName().equals(name)) {
						return component.getAccessor().invoke(target);
					}
				}
			}
			else {
				for (PropertyDescriptor descriptor : Introspector.getBeanInfo(target.getClass(), Object.class)
					.getPropertyDescriptors()) {
					if (descriptor.getName().equals(name) && descriptor.getReadMethod() != null) {
						return descriptor.getReadMethod().invoke(target);
					}
				}
			}
		}
		catch (ReflectiveOperationException | java.beans.IntrospectionException exception) {
			throw new IllegalStateException("无法读取权限参数属性", exception);
		}
		throw invalid("参数对象未声明对应属性");
	}

	/**
	 * 展开明确集合段并限制总数量。
	 * @param output 输出结果
	 * @param value 当前值
	 * @param collection 是否声明集合展开
	 */
	private void expand(List<Object> output, Object value, boolean collection) {
		if (collection && value != null) {
			if (!(value instanceof Collection<?> items)) {
				throw invalid("集合展开路径未指向集合");
			}
			if (items.size() > MAX_VALUES) {
				throw invalid("权限参数集合超过上限");
			}
			output.addAll(items);
		}
		else {
			output.add(value);
		}
		if (output.size() > MAX_VALUES) {
			throw invalid("权限参数展开超过上限");
		}
	}

	/**
	 * @param segment 路径段 @return 不含集合标记的属性名称
	 */
	private String segmentName(String segment) {
		return segment.endsWith("[]") ? segment.substring(0, segment.length() - 2) : segment;
	}

	/**
	 * @param message 配置错误摘要 @return 拒绝执行的配置异常
	 */
	private IllegalStateException invalid(String message) {
		return new IllegalStateException(message);
	}

}
