package io.ontoaxis.platform.security.permission;

/**
 * 为方法拦截器提供实时授权判断，授权数据由专属提供端读取，事务与并发由业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface PermissionEvaluator {

	/**
	 * 检查当前可信主体的功能权限，失败时抛出异常。
	 * @param permissionCode 代码注册的权限编码
	 */
	void checkPermission(String permissionCode);

}
