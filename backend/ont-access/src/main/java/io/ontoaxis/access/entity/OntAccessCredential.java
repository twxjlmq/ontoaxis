package io.ontoaxis.access.entity;

import java.time.OffsetDateTime;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.ontoaxis.core.entity.AbstractRecordEntity;

/**
 * 保存个人令牌摘要或 Keycloak 客户端映射，禁止把实体用作响应或审计快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "ont_access_credential", comment = "访问凭据与应用映射")
public class OntAccessCredential extends AbstractRecordEntity {

	@Column(name = "issuer", length = 512, nullable = false, comment = "可信签发者")
	private String issuer;

	@Column(name = "subject", length = 255, nullable = false, comment = "个人主体或已验证的服务账号主体")
	private String subject;

	@Column(name = "owner_subject", length = 255, nullable = false, comment = "个人所有者或应用负责人主体")
	private String ownerSubject;

	@Column(name = "owner_name", length = 255, nullable = false, comment = "登记时的负责人显示名")
	private String ownerName;

	@Column(name = "name", length = 80, nullable = false, comment = "凭据或应用名称")
	private String name;

	@Column(name = "scopes", length = 512, nullable = false, comment = "允许访问的功能编码，逗号分隔")
	private String scopes;

	@Column(name = "digest", length = 64, comment = "个人令牌的 SHA-256 摘要，机器应用为空")
	private String digest;

	@Column(name = "client_id", length = 255, comment = "Keycloak 机密客户端标识，个人令牌为空")
	private String clientId;

	@Column(name = "role_id", length = 50, comment = "普通业务角色稳定标识，个人令牌为空")
	private String roleId;

	@Column(name = "purpose", length = 300, comment = "应用用途，个人令牌为空")
	private String purpose;

	@Column(name = "valid_after", nullable = false, comment = "生效时刻，早于此时签发的机器令牌被拒绝")
	private OffsetDateTime validAfter;

	@Column(name = "expires_at", comment = "个人令牌到期时刻，机器 JWT 由签发者限定")
	private OffsetDateTime expiresAt;

	@Column(name = "revoked_at", comment = "个人令牌撤销或应用停用时间，生效时为空")
	private OffsetDateTime revokedAt;

	@Column(name = "last_used_at", comment = "最后一次通过身份及授权校验的时刻")
	private OffsetDateTime lastUsedAt;

	@Column(name = "mcp_tools", length = 1024, nullable = false, comment = "允许的 MCP 工具")
	private String mcpTools = "";

	@Column(name = "mcp_resources", columnDefinition = "text", nullable = false, comment = "允许的 MCP 资源")
	private String mcpResources = "";

	/**
	 * @return 应用工具清单
	 */
	public String getMcpTools() {
		return mcpTools;
	}

	/**
	 * @param tools 校验通过的工具清单
	 */
	public void setMcpTools(String tools) {
		this.mcpTools = tools;
	}

	/**
	 * @return 应用资源范围
	 */
	public String getMcpResources() {
		return mcpResources;
	}

	/**
	 * @param resources 校验通过的资源范围
	 */
	public void setMcpResources(String resources) {
		this.mcpResources = resources;
	}

	@Version
	@Column(name = "version", nullable = false, comment = "管理变更版本")
	private long version;

	/**
	 * @return 可信签发者
	 */
	public String getIssuer() {
		return this.issuer;
	}

	/**
	 * @param issuer 可信签发者
	 */
	public void setIssuer(String issuer) {
		this.issuer = issuer;
	}

	/**
	 * @return 个人主体或已验证的服务账号主体
	 */
	public String getSubject() {
		return this.subject;
	}

	/**
	 * @param subject 个人主体或已验证的服务账号主体
	 */
	public void setSubject(String subject) {
		this.subject = subject;
	}

	/**
	 * @return 个人所有者或应用负责人主体
	 */
	public String getOwnerSubject() {
		return this.ownerSubject;
	}

	/**
	 * @param ownerSubject 个人所有者或应用负责人主体
	 */
	public void setOwnerSubject(String ownerSubject) {
		this.ownerSubject = ownerSubject;
	}

	/**
	 * @return 登记时的负责人显示名
	 */
	public String getOwnerName() {
		return this.ownerName;
	}

	/**
	 * @param ownerName 登记时的负责人显示名
	 */
	public void setOwnerName(String ownerName) {
		this.ownerName = ownerName;
	}

	/**
	 * @return 凭据或应用名称
	 */
	public String getName() {
		return this.name;
	}

	/**
	 * @param name 凭据或应用名称
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return 允许访问的功能编码，逗号分隔
	 */
	public String getScopes() {
		return this.scopes;
	}

	/**
	 * @param scopes 允许访问的功能编码，逗号分隔
	 */
	public void setScopes(String scopes) {
		this.scopes = scopes;
	}

	/**
	 * @return 个人令牌的 SHA-256 摘要，机器应用为空
	 */
	public String getDigest() {
		return this.digest;
	}

	/**
	 * @param digest 个人令牌的 SHA-256 摘要，机器应用为空
	 */
	public void setDigest(String digest) {
		this.digest = digest;
	}

	/**
	 * @return Keycloak 机密客户端标识，个人令牌为空
	 */
	public String getClientId() {
		return this.clientId;
	}

	/**
	 * @param clientId Keycloak 机密客户端标识，个人令牌为空
	 */
	public void setClientId(String clientId) {
		this.clientId = clientId;
	}

	/**
	 * @return 普通业务角色稳定标识，个人令牌为空
	 */
	public String getRoleId() {
		return this.roleId;
	}

	/**
	 * @param roleId 普通业务角色稳定标识，个人令牌为空
	 */
	public void setRoleId(String roleId) {
		this.roleId = roleId;
	}

	/**
	 * @return 应用用途，个人令牌为空
	 */
	public String getPurpose() {
		return this.purpose;
	}

	/**
	 * @param purpose 应用用途，个人令牌为空
	 */
	public void setPurpose(String purpose) {
		this.purpose = purpose;
	}

	/**
	 * @return 生效时刻，早于此时签发的机器令牌被拒绝
	 */
	public OffsetDateTime getValidAfter() {
		return this.validAfter;
	}

	/**
	 * @param validAfter 生效时刻，早于此时签发的机器令牌被拒绝
	 */
	public void setValidAfter(OffsetDateTime validAfter) {
		this.validAfter = validAfter;
	}

	/**
	 * @return 个人令牌到期时刻，机器 JWT 由签发者限定
	 */
	public OffsetDateTime getExpiresAt() {
		return this.expiresAt;
	}

	/**
	 * @param expiresAt 个人令牌到期时刻，机器 JWT 由签发者限定
	 */
	public void setExpiresAt(OffsetDateTime expiresAt) {
		this.expiresAt = expiresAt;
	}

	/**
	 * @return 个人令牌撤销或应用停用时间，生效时为空
	 */
	public OffsetDateTime getRevokedAt() {
		return this.revokedAt;
	}

	/**
	 * @param revokedAt 个人令牌撤销或应用停用时间，生效时为空
	 */
	public void setRevokedAt(OffsetDateTime revokedAt) {
		this.revokedAt = revokedAt;
	}

	/**
	 * @return 最后一次通过身份及授权校验的时刻
	 */
	public OffsetDateTime getLastUsedAt() {
		return this.lastUsedAt;
	}

	/**
	 * @param lastUsedAt 最后一次通过身份及授权校验的时刻
	 */
	public void setLastUsedAt(OffsetDateTime lastUsedAt) {
		this.lastUsedAt = lastUsedAt;
	}

	/**
	 * @return 管理变更版本
	 */
	public long getVersion() {
		return this.version;
	}

}
