package io.ontoaxis.web.capability;

import io.ontoaxis.core.capability.PermissionDefinition;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.ontoaxis.core.security.permission.RequiresPermission;

import org.springframework.aop.framework.autoproxy.AutoProxyUtils;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Controller;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * 从已装配 Controller 的实际映射方法读取权限注解，不实例化控制器或扫描未启用模块。
 * <p>
 * 支持组合/接口注解及代理目标类型。模块元数据采用三段式权限编码的第一段，不用于方法路由。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class PermissionAnnotationScanner
		implements java.util.function.Supplier<List<io.ontoaxis.core.capability.PermissionDefinition>> {

	@Override
	public List<io.ontoaxis.core.capability.PermissionDefinition> get() {
		return scan();
	}

	private final ConfigurableListableBeanFactory beanFactory;

	/**
	 * @param beanFactory 当前应用的只读 Bean 定义与类型入口
	 */
	public PermissionAnnotationScanner(ConfigurableListableBeanFactory beanFactory) {
		this.beanFactory = beanFactory;
	}

	/**
	 * 收集实际映射入口声明，保留重复编码供统一目录验证一致性。
	 * @return 注解中的权限定义，不包含普通 helper 或未装配控制器
	 */
	public List<PermissionDefinition> scan() {
		List<PermissionDefinition> definitions = new ArrayList<>();
		for (String name : this.beanFactory.getBeanDefinitionNames()) {
			Object originalType = this.beanFactory.getMergedBeanDefinition(name)
				.getAttribute(AutoProxyUtils.ORIGINAL_TARGET_CLASS_ATTRIBUTE);
			Class<?> type = originalType instanceof Class<?> target ? target : this.beanFactory.getType(name, false);
			if (type == null) {
				continue;
			}
			Class<?> userType = ClassUtils.getUserClass(type);
			if (!AnnotatedElementUtils.hasAnnotation(userType, Controller.class)) {
				continue;
			}
			Map<Method, RequiresPermission> methods = MethodIntrospector.selectMethods(userType,
					(MethodIntrospector.MetadataLookup<RequiresPermission>) method -> {
						if (!AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
							return null;
						}
						return AnnotatedElementUtils.findMergedAnnotation(method, RequiresPermission.class);
					});
			methods.forEach((method, permission) -> definitions.add(definition(method, permission)));
		}
		return List.copyOf(definitions);
	}

	/**
	 * 校验可拦截的入口及显示元数据，失败时阻止目录初始化。
	 * @param method 实际映射方法
	 * @param permission 当前声明
	 * @return 可信权限元数据
	 */
	private PermissionDefinition definition(Method method, RequiresPermission permission) {
		if (!Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers())
				|| Modifier.isFinal(method.getModifiers())) {
			throw new IllegalArgumentException("权限入口必须为可代理的公开实例方法：" + method.toGenericString());
		}
		if (!permission.label().equals(permission.label().strip())) {
			throw new IllegalArgumentException("权限名称不能含首尾空白：" + permission.value());
		}
		return new PermissionDefinition(permission.value(), permission.label(), permission.value().split(":", -1)[0]);
	}

}
