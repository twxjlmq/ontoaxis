package io.ontoaxis.access.repository;

import java.util.List;
import java.util.Set;
import io.ontoaxis.access.service.RoleView;
import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.capability.PermissionDefinition;

/**
 * 定义访问管理持久化能力，不承担当前会话的业务授权判定。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public interface AccessManagementRepository {

	/**
	 * 查询数据库可用性。
	 * @return 是否装配数据库
	 */
	boolean available();

	/**
	 * 获取固定事务锁，所有权限写入与业务写入使用相同顺序。
	 */
	void lock();

	/**
	 * 查询稳定身份当前有效权限。
	 * @param identity 可信身份
	 * @return 权限集合
	 */
	Set<String> permissions(AuthenticatedIdentity identity);

	/**
	 * 查询管理员关系。
	 * @param identity 可信身份
	 * @return 是否管理员
	 */
	boolean administrator(AuthenticatedIdentity identity);

	/**
	 * 查询角色。
	 * @param code 角色编码
	 * @return 角色投影
	 */
	RoleView role(String code);

	/**
	 * 分页查询角色。
	 * @param q 搜索词
	 * @param page 页码
	 * @param size 页大小
	 * @return 分页结果
	 */
	AccessPage<RoleView> roles(String q, int page, int size);

	/**
	 * 创建普通角色。
	 * @param code 编码
	 * @param name 名称
	 * @param enabled 是否启用
	 * @return 新角色
	 */
	RoleView create(String code, String name, boolean enabled);

	/**
	 * 更新角色并推进版本。
	 * @param code 编码
	 * @param name 名称
	 * @param enabled 状态
	 * @param version 预期版本
	 */
	void update(String code, String name, boolean enabled, long version);

	/**
	 * 推进聚合版本。
	 * @param code 编码
	 * @param version 预期版本
	 */
	void bump(String code, long version);

	/**
	 * 删除无成员角色。
	 * @param code 编码
	 * @param version 预期版本
	 */
	void delete(String code, long version);

	/**
	 * 查询权限关联。
	 * @param code 角色编码
	 * @return 权限编码
	 */
	List<String> rolePermissions(String code);

	/**
	 * 替换权限关联。
	 * @param code 角色编码
	 * @param permissions 权限集合
	 */
	void savePermissions(String code, Set<String> permissions);

	/**
	 * 分页查询身份目录。
	 * @param q 搜索词
	 * @param page 页码
	 * @param size 页大小
	 * @return 目录分页
	 */
	AccessPage<IdentityView> identities(String q, int page, int size);

	/**
	 * 查询有界成员清单。
	 * @param code 角色编码
	 * @return 成员，超过首期限额拒绝
	 */
	List<IdentityView> members(String code);

	/**
	 * 校验目录身份存在。
	 * @param issuer 签发者
	 * @param subject 主体
	 * @return 是否存在
	 */
	boolean known(String issuer, String subject);

	/**
	 * 修改成员关系。
	 * @param code 角色编码
	 * @param issuer 签发者
	 * @param subject 主体
	 * @param assign 是否新增
	 */
	void member(String code, String issuer, String subject, boolean assign);

	/**
	 * 更新最小身份信息。
	 * @param identity 验证后的身份
	 */
	void observe(AuthenticatedIdentity identity);

	/**
	 * 保存目标与权限快照。
	 * @param actor 操作者
	 * @param operation 操作
	 * @param role 角色快照
	 * @param issuer 目标签发者
	 * @param subject 目标主体
	 */
	void audit(AuthenticatedIdentity actor, String operation, RoleView role, String issuer, String subject);

	/**
	 * 启动同步可信模块声明，保留停用状态。
	 * @param definitions 权限定义
	 */
	void synchronize(List<PermissionDefinition> definitions);

	/**
	 * 查询指定编码中仍启用的权限。
	 * @param codes 待校验编码
	 * @return 有效编码
	 */
	List<String> enabledPermissions(List<String> codes);

}
