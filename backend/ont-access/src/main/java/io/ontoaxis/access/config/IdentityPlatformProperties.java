package io.ontoaxis.access.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 配置身份目录根群组，凭据仅来自独立OAuth2客户端注册。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@ConfigurationProperties("ontoaxis.identity-directory")
public class IdentityPlatformProperties {

	private String rootGroupId;

	/**
	 * @return 部门根群组稳定ID
	 */
	public String getRootGroupId() {
		return this.rootGroupId;
	}

	/**
	 * @param rootGroupId 部门根群组稳定ID
	 */
	public void setRootGroupId(String rootGroupId) {
		this.rootGroupId = rootGroupId;
	}

}
