package io.ontoaxis.platform;

/**
 * 定义可信 OIDC 身份进入本枢的最小准入契约。
 *
 * <p>
 * 由 access 实现，{@link AdmittedOidcUserService} 和 {@link IdentityAdmissionFilter}
 * 共用，不赋予业务资源权限。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public interface IdentityAdmissionService {

	/**
	 * 判断稳定身份当前是否可以访问本枢。
	 * @param issuer 已经框架验证的身份签发者
	 * @param subject 身份源内不可变主体标识
	 * @return 当前允许访问时为 true
	 */
	boolean isAdmitted(String issuer, String subject);

}
