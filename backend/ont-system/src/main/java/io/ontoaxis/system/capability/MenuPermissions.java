package io.ontoaxis.system.capability;

/**
 * 声明系统模块已实现的菜单功能能力编码，不属于业务服务职责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class MenuPermissions {

	private MenuPermissions() {
	}

	/** 已实现功能的稳定权限编码。 */
	public static final String READ_PERMISSION = "system:menu:read";

	/** 已实现功能的稳定权限编码。 */
	public static final String CREATE_PERMISSION = "system:menu:create";

	/** 已实现功能的稳定权限编码。 */
	public static final String UPDATE_PERMISSION = "system:menu:update";

	/** 已实现功能的稳定权限编码。 */
	public static final String DELETE_PERMISSION = "system:menu:delete";

	/** 已实现功能的稳定权限编码。 */
	public static final String MANAGE_PERMISSION = READ_PERMISSION;

}
