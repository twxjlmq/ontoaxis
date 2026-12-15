package io.ontoaxis.basic.capability;

/**
 * 字典的功能权限编码。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class DictionaryPermissions {

	private DictionaryPermissions() {
	}

	/** 查看字典。 */
	public static final String READ = "system:dictionary:read";

	/** 新增字典。 */
	public static final String CREATE = "system:dictionary:create";

	/** 修改字典。 */
	public static final String UPDATE = "system:dictionary:update";

	/** 删除字典。 */
	public static final String DELETE = "system:dictionary:delete";

	/** 发布字典。 */
	public static final String PUBLISH = "system:dictionary:publish";

}
