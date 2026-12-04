package io.ontoaxis.access.repository;

/**
 * 定义访问模块拥有的管理员授权与初始化审计持久边界。
 *
 * <p>
 * {@link JooqAdministratorRepository} 仅访问 ont_access 的生成表对象。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public interface AdministratorRepository {

	/**
	 * 查询稳定身份的管理员授权。
	 * @param issuer 身份签发者
	 * @param subject 稳定主体标识
	 * @return 授权存在时为 true
	 */
	boolean exists(String issuer, String subject);

	/**
	 * 写入首次授权和对应审计，不自行开启或提交事务。
	 * @param issuer 身份签发者
	 * @param subject 稳定主体标识
	 */
	void insertInitialGrant(String issuer, String subject);

}
