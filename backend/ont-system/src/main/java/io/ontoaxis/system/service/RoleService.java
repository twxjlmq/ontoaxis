package io.ontoaxis.system.service;

/**
 * 统一提供本枢角色关联和功能权限判定，不管理身份平台账号。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleService extends io.ontoaxis.platform.security.identity.RoleAdmissionLookup {

	/**
	 * 判断身份是否至少关联一个有效角色，用于应用准入。
	 * @param issuer 可信身份签发者
	 * @param subject 稳定主体标识
	 * @return 存在有效角色时为 true，不代表具有所有功能权限
	 */
	boolean hasAnyRole(String issuer, String subject);

	/**
	 * 判断稳定身份是否关联有效角色。
	 * @param issuer 可信身份签发者
	 * @param subject 稳定主体标识
	 * @param roleCode 角色编码
	 * @return 有效角色关联存在时为 true
	 */
	boolean hasRole(String issuer, String subject, String roleCode);

	/**
	 * 通过有效角色与权限关联判定功能权限。
	 * @param issuer 可信身份签发者
	 * @param subject 稳定主体标识
	 * @param permissionCode 权限编码
	 * @return 存在有效授权路径时为 true
	 */
	boolean hasPermission(String issuer, String subject, String permissionCode);

	/**
	 * 原子建立可信角色关联及审计；加入现有业务事务或独立开启事务，不接受用户密码或复制账号。
	 * @param issuer 可信身份签发者
	 * @param subject 稳定主体标识
	 * @param roleCode 已定义且启用的角色编码
	 */
	void assignRole(String issuer, String subject, String roleCode);

}
