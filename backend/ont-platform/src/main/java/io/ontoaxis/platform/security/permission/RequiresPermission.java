package io.ontoaxis.platform.security.permission;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明 HTTP 方法的功能权限、目标参数及可选数据范围检查，不枚举业务操作策略。
 * <p>
 * 参数仅支持具名参数与属性路径，不支持任意SpEL、Bean调用或SQL。指定resourceId后必须取得目标事实并完成数据检查，缺失或歧义不得降级。授权读取策略统一由访问层负责，业务事务及版本由业务用例负责。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresPermission {

	/**
	 * @return 稳定操作权限编码，由所属模块声明并与角色权限关联
	 */
	String value();

	/**
	 * @return 权限目录显示名称；同一编码的所有接口必须一致，不能留空
	 */
	String label();

	/**
	 * @return 可选只读Bean名称；显式配置优先，未指定时按权限前两段唯一匹配
	 */
	String dataProvider() default "";

	/**
	 * @return 可选目标参数路径，例如#id或#request.id；未配置时只检查功能权限
	 */
	String resourceId() default "";

}
