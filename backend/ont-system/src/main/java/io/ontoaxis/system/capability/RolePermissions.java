package io.ontoaxis.system.capability;

/**
 * 声明系统模块已实现的角色功能能力编码，不属于业务服务职责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class RolePermissions {

	private RolePermissions() {
	}

	/** 已实现功能的稳定权限编码。 */
	public static final String READ_PERMISSION = "system:role:read";

	/** 已实现功能的稳定权限编码。 */
	public static final String CREATE_PERMISSION = "system:role:create";

	/** 已实现功能的稳定权限编码。 */
	public static final String UPDATE_PERMISSION = "system:role:update";

	/** 已实现功能的稳定权限编码。 */
	public static final String DELETE_PERMISSION = "system:role:delete";

	/** 已实现功能的稳定权限编码。 */
	public static final String MEMBERS_PERMISSION = "system:role:members";

	/** 已实现功能的稳定权限编码。 */
	public static final String MANAGE_PERMISSION = "system:role:authorize";

}
