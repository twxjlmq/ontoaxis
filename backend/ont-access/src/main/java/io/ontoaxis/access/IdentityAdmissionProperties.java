package io.ontoaxis.access;

import java.util.Set;

import io.ontoaxis.access.service.impl.DefaultIdentityAdmissionService;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 配置首个登录闭环可接入的稳定身份列表。
 *
 * <p>
 * 只控制进入应用，不授予业务角色；未来持久身份状态通过 {@link DefaultIdentityAdmissionService} 的公开边界演进。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@ConfigurationProperties("ontoaxis.identity")
public record IdentityAdmissionProperties(Set<String> allowedSubjects) {

	/**
	 * 将缺省名单转换为空名单，默认拒绝所有身份。
	 * @param allowedSubjects 允许登录的稳定主体标识，不是用户名
	 */
	public IdentityAdmissionProperties {
		allowedSubjects = allowedSubjects == null ? Set.of() : Set.copyOf(allowedSubjects);
	}

}
