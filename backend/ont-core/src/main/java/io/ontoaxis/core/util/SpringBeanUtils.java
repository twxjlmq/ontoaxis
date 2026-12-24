package io.ontoaxis.core.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.annotation.AnnotationAwareOrderComparator;
import org.springframework.stereotype.Component;

/**
 * 提供对 Spring 已注册 Bean 的静态访问入口。
 *
 * <p>
 * 由组件扫描自动注册并持有当前应用上下文，供无法使用构造器注入的通用基类或适配边界按类型、名称查询
 * Bean；业务服务和业务规则应优先使用构造器注入，不通过本工具隐藏关键协作者。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public final class SpringBeanUtils implements ApplicationContextAware {

	private static volatile ApplicationContext applicationContext;

	/**
	 * 保存当前应用的 Spring 上下文。
	 * @param applicationContext Spring 应用上下文
	 * @throws BeansException 上下文设置失败
	 */
	@Override
	public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
		SpringBeanUtils.applicationContext = applicationContext;
	}

	/**
	 * 按类型获取唯一注册的 Bean。
	 * @param requiredType Bean 类型
	 * @param <T> Bean 类型
	 * @return 已注册的 Bean 实例
	 * @throws IllegalStateException Spring 上下文尚未初始化
	 */
	public static <T> T getBean(Class<T> requiredType) {
		return requireApplicationContext().getBean(requiredType);
	}

	/**
	 * 按名称和类型获取 Bean。
	 * @param beanName Bean 名称
	 * @param requiredType Bean 类型
	 * @param <T> Bean 类型
	 * @return 已注册的 Bean 实例
	 * @throws IllegalStateException Spring 上下文尚未初始化
	 */
	public static <T> T getBean(String beanName, Class<T> requiredType) {
		return requireApplicationContext().getBean(beanName, requiredType);
	}

	/**
	 * 按名称获取 Bean。
	 * @param beanName Bean 名称
	 * @return 已注册的 Bean 实例
	 * @throws IllegalStateException Spring 上下文尚未初始化
	 */
	public static Object getBean(String beanName) {
		return requireApplicationContext().getBean(beanName);
	}

	/**
	 * 按类型获取全部已注册的 Bean。
	 * @param requiredType Bean 类型
	 * @param <T> Bean 类型
	 * @return Bean 名称与实例映射
	 * @throws IllegalStateException Spring 上下文尚未初始化
	 */
	public static <T> Map<String, T> getBeansOfType(Class<T> requiredType) {
		return requireApplicationContext().getBeansOfType(requiredType);
	}

	/**
	 * 按类型获取全部已注册的 Bean 列表，保持 Spring 默认的注册顺序，不按排序注解重新排序。
	 * @param requiredType Bean 接口或类型
	 * @param <T> Bean 类型
	 * @return 按默认顺序排列的不可变 Bean 列表
	 * @throws IllegalStateException Spring 上下文尚未初始化
	 */
	public static <T> List<T> getBeans(Class<T> requiredType) {
		Map<String, T> beans = requireApplicationContext().getBeansOfType(requiredType);
		return List.copyOf(beans.values());
	}

	/**
	 * 按类型获取全部已注册的 Bean 列表，并按实现类上的排序注解升序排列。
	 *
	 * <p>
	 * 支持 Spring 的 {@code @Order}、{@code Ordered}、{@code PriorityOrdered} 及
	 * {@code @Priority} 排序语义；未声明顺序的 Bean 排在已声明顺序的 Bean 之后，顺序相同的 Bean 保持注册顺序。
	 * </p>
	 * @param requiredType Bean 接口或类型
	 * @param <T> Bean 类型
	 * @return 按排序注解升序排列的不可变 Bean 列表
	 * @throws IllegalStateException Spring 上下文尚未初始化
	 */
	public static <T> List<T> getOrderedBeans(Class<T> requiredType) {
		List<T> beans = new ArrayList<>(getBeans(requiredType));
		AnnotationAwareOrderComparator.sort(beans);
		return List.copyOf(beans);
	}

	/**
	 * 获取当前应用上下文，未初始化时明确失败。
	 * @return Spring 应用上下文
	 */
	private static ApplicationContext requireApplicationContext() {
		ApplicationContext context = applicationContext;
		if (context == null) {
			throw new IllegalStateException("Spring应用上下文尚未初始化");
		}
		return context;
	}

}
