package io.ontoaxis.access.repository;

import java.util.List;
import java.util.Set;

import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

/**
 * 保存身份角色关联并查询有效角色。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SubjectRoleRepository {

	/**
	 * 查询可信身份是否关联有效系统管理员角色。
	 * @param identity 已验证的最小身份信息
	 * @return 是否关联有效系统管理员角色
	 */
	boolean isAdministrator(AuthenticatedIdentity identity);

	/**
	 * 查询角色成员，超过首期管理上限拒绝。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 按身份稳定排序的有界成员清单
	 */
	List<IdentityView> findRoleMembers(String roleId);

	/**
	 * 幂等新增成员关联，返回是否实际插入。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param issuer 可信签发者
	 * @param subject 签发者内稳定主体标识
	 * @return 是否实际发生关联变更
	 */
	boolean insertRoleMember(String roleId, String issuer, String subject);

	/**
	 * 幂等撤销成员关联，返回是否实际删除。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param issuer 可信签发者
	 * @param subject 签发者内稳定主体标识
	 * @return 是否实际发生关联变更
	 */
	boolean deleteRoleMember(String roleId, String issuer, String subject);

	/**
	 * 查询身份通过启用角色得到的角色编码。
	 * @param issuer 可信签发者
	 * @param subject 签发者内稳定主体标识
	 * @return 身份关联的启用角色编码
	 */
	Set<String> findEffectiveRoleCodes(String issuer, String subject);

}
