package io.ontoaxis.core.security.identity;

/**
 * 提供登录准入所需的最小有效角色事实，不暴露角色业务写入。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleAdmissionLookup {

	/**
	 * 读取主体是否具备应用准入所需的有效角色。
	 * @param issuer 签发者
	 * @param subject 稳定主体
	 * @return 是否存在启用角色
	 */
	boolean hasAnyRole(String issuer, String subject);

	/**
	 * 查询本地暂停状态，优先于角色及准入名单。
	 * @param issuer 签发者
	 * @param subject 身份标识
	 * @return 是否暂停
	 */
	boolean isSuspended(String issuer, String subject);

}
