package io.ontoaxis.platform.security.permission;

/**
 * 为方法拦截器提供实时授权判断，业务模块负责权限来源和写入锁策略。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface PermissionEvaluator {

	/**
	 * 检查当前可信主体的功能权限，失败时抛出异常。
	 * @param permissionCode 代码注册的权限编码
	 * @param write 是否要求已有事务及授权写锁
	 */
	void checkPermission(String permissionCode, boolean write);

}
