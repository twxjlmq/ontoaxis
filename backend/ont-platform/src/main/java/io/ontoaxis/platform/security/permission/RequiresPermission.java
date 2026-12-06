package io.ontoaxis.platform.security.permission;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明 Service 公共方法执行所需的稳定功能权限编码。
 * <p>
 * 仅作用于 Spring 代理调用；写入口必须同时声明事务，拦截器在事务内加锁后重新鉴权。 不用于资源实例、字段或查询范围授权，不支持表达式。禁止依赖同类内部调用触发拦截。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresPermission {

	/**
	 * 获取代码注册的权限编码。
	 * @return 单个稳定权限编码
	 */
	String value();

	/**
	 * 是否要求在已有事务内取得授权写锁后检查权限。
	 * @return 写入入口为 true，普通查询为 false
	 */
	boolean write() default false;

}
