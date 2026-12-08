package io.ontoaxis.system.capability;

/**
 * 声明系统模块已实现的操作类型功能能力编码，不属于业务服务职责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class OperationTypePermissions {

	private OperationTypePermissions() {
	}

	/** 已实现功能的稳定权限编码。 */
	public static final String READ_PERMISSION = "system:operation-type:read";

	/** 已实现功能的稳定权限编码。 */
	public static final String CREATE_PERMISSION = "system:operation-type:create";

	/** 已实现功能的稳定权限编码。 */
	public static final String UPDATE_PERMISSION = "system:operation-type:update";

	/** 已实现功能的稳定权限编码。 */
	public static final String DELETE_PERMISSION = "system:operation-type:delete";

}
