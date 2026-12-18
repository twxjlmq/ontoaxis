package io.ontoaxis.core.security.permission;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明本次 HTTP 操作依赖的已有能力，必须与 {@link RequiresPermission} 同时使用。
 * 所有依赖均通过同一请求的功能权限检查，不产生新目录项，不改变主操作的数据范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PermissionDependencies {

	/**
	 * @return 必须同时具备的操作编码，如预览数据集所依赖的来源读取和执行权限
	 */
	String[] value();

}
