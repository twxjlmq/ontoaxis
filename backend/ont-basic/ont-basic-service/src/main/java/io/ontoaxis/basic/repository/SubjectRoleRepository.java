package io.ontoaxis.basic.repository;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.IdentityDTO;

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
	List<IdentityDTO> findRoleMembers(String roleId);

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

	/**
	 * @param roleId 角色
	 * @param issuer 目标签发者
	 * @param subject 目标主体
	 * @param metadata 可信来源
	 * @return 是否实际插入
	 */
	boolean insertRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata);

	/**
	 * @param roleId 角色
	 * @param issuer 目标签发者
	 * @param subject 目标主体
	 * @param metadata 可信来源
	 * @return 是否实际删除
	 */
	boolean deleteRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata);

	/**
	 * @param roleId 角色
	 * @param issuer 已验证签发者
	 * @param subject 已验证主体
	 * @return 是否实际插入初始成员
	 */
	boolean insertInitialRoleMember(String roleId, String issuer, String subject);

}
