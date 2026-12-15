package io.ontoaxis.basic.capability;

/**
 * 系统参数的功能权限编码。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class SystemParameterPermissions {

	private SystemParameterPermissions() {
	}

	/** 查看系统参数。 */
	public static final String READ = "system:parameter:read";

	/** 修改系统参数。 */
	public static final String UPDATE = "system:parameter:update";

}
