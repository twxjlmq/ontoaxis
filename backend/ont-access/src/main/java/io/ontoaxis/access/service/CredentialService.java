package io.ontoaxis.access.service;

import java.util.List;
import java.util.Set;

import io.ontoaxis.access.dto.MachineMcpDTO;
import io.ontoaxis.access.dto.CredentialDTO;
import io.ontoaxis.access.dto.CredentialIdentityDTO;
import io.ontoaxis.access.dto.IssuedTokenDTO;
import io.ontoaxis.access.dto.MachineApplicationDTO;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 个人令牌与机器应用的凭据生命周期。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface CredentialService {

	/**
	 * @param scope 接入应用可见范围
	 * @param id 应用标识
	 * @return 已授权工具、资源及最近调用
	 */
	MachineMcpDTO machineMcp(UserDataScopeDTO scope, String id);

	/**
	 * @param actor 管理员身份
	 * @param scope 应用可见范围
	 * @param id 应用标识
	 * @param version 凭据版本
	 * @param tools 工具清单
	 * @param resources 资源清单
	 */
	void saveMachineMcp(AuthenticatedIdentity actor, UserDataScopeDTO scope, String id, long version, Set<String> tools,
			Set<String> resources);

	/**
	 * @param identity 已认证的个人或应用凭据
	 * @param actor 实际服务主体
	 * @param tool 工具名
	 * @param status 执行状态
	 * @param durationMs 耗时毫秒
	 */
	void recordMcpCall(CredentialIdentityDTO identity, AuthenticatedIdentity actor, String tool, String status,
			long durationMs);

	/**
	 * 分页读取安全元数据，个人令牌仅限本人。
	 * @param actor 当前已验证身份
	 * @param page 页码
	 * @param size 每页条数
	 * @return 元数据页
	 */
	AccessPage<CredentialDTO> findPersonalTokens(AuthenticatedIdentity actor, int page, int size);

	/**
	 * 按授权范围分页查询机器应用。
	 * @param scope 服务端核实的负责人范围
	 * @param page 页码
	 * @param size 每页条数
	 * @return 应用元数据页
	 */
	AccessPage<CredentialDTO> findMachineApplications(UserDataScopeDTO scope, int page, int size);

	/**
	 * 保留当前身份源中尚未登记的客户端。
	 * @param issuer 可信身份签发者
	 * @param ids 当前页的独立服务客户端
	 * @return 未绑定的标识
	 */
	List<String> availableClients(String issuer, List<String> ids);

	/**
	 * 创建有限期令牌并且只交付一次原文。
	 * @param actor 当前已验证身份
	 * @param permissions 当前可委派权限
	 * @param name 令牌名称
	 * @param scopes 允许范围
	 * @param days 有效天数，缺省 7 天
	 * @return 一次性令牌
	 */
	IssuedTokenDTO createToken(AuthenticatedIdentity actor, Set<String> permissions, String name, Set<String> scopes,
			Integer days);

	/**
	 * 在同一事务撤销旧令牌，按原期限和范围签发替代令牌。
	 * @param actor 当前已验证身份
	 * @param permissions 当前可委派权限
	 * @param id 凭据标识
	 * @param version 预期管理版本
	 * @return 一次性替代令牌
	 */
	IssuedTokenDTO rotateToken(AuthenticatedIdentity actor, Set<String> permissions, String id, long version);

	/**
	 * 撤销本人的令牌。
	 * @param actor 当前已验证身份
	 * @param id 凭据标识
	 * @param version 预期管理版本
	 */
	void revokeToken(AuthenticatedIdentity actor, String id, long version);

	/**
	 * 登记或修改机器应用，绑定的客户端和服务主体不可替换。
	 * @param actor 当前已验证身份
	 * @param permissions 当前可委派权限
	 * @param id 创建时为空，编辑时为应用标识
	 * @param command 在线核验后的配置
	 */
	void saveMachine(AuthenticatedIdentity actor, Set<String> permissions, String id, MachineApplicationDTO command);

	/**
	 * 启用时重新核验身份并拒绝之前签发的令牌，停用无需依赖上游。
	 * @param actor 当前已验证身份
	 * @param id 凭据标识
	 * @param version 预期管理版本
	 * @param enabled 是否启用
	 * @param subject 启用时重新核验的服务主体
	 */
	void changeMachineState(AuthenticatedIdentity actor, String id, long version, boolean enabled, String subject);

	/**
	 * 推进机器签发时间下限，使之前签发的 JWT 失效。
	 * @param actor 当前已验证身份
	 * @param id 凭据标识
	 * @param version 预期管理版本
	 */
	void invalidateMachineTokens(AuthenticatedIdentity actor, String id, long version);

	/**
	 * 按摘要读取个人令牌当前状态。
	 * @param digest 服务端计算的摘要
	 * @return 身份核验事实
	 */
	CredentialIdentityDTO findToken(String digest);

	/**
	 * 按可信签发者及客户端读取应用当前状态。
	 * @param issuer 可信签发者
	 * @param clientId 客户端标识
	 * @return 身份核验事实
	 */
	CredentialIdentityDTO findMachine(String issuer, String clientId);

	/**
	 * 重新检查版本与时效并记录本次已授权使用。
	 * @param credential 校验前的凭据事实
	 * @param actor 当前已验证身份
	 */
	void recordUse(CredentialIdentityDTO credential, AuthenticatedIdentity actor);

	/**
	 * 确认前锁定本人的原始令牌，重新核实有效期、版本及委派范围。
	 * @param actor 确认人
	 * @param id 原个人令牌标识
	 * @param version 发起确认时的令牌版本
	 * @param required 本次操作必需的范围
	 */
	void requirePersonal(AuthenticatedIdentity actor, String id, long version, Set<String> required);

}
