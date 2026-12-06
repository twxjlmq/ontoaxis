package io.ontoaxis.app.config;

import io.ontoaxis.platform.config.LoginRedirectProperties;
import io.ontoaxis.platform.controller.LoginLandingController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * 验证登录跳转默认行为、本机开发地址和不可信目标拒绝策略。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class LoginRedirectTest {

	/** 未设置地址时保持生产同源首页。 */
	@Test
	void defaultsToSameOriginRoot() throws Exception {
		assertRedirect(new LoginRedirectProperties(null), "/");
	}

	/** 显式配置的 Vite 根地址可用于成功跳转。 */
	@Test
	void redirectsToConfiguredDevelopmentRoot() throws Exception {
		assertRedirect(new LoginRedirectProperties("http://localhost:5175/"), "http://localhost:5175/");
	}

	/**
	 * 协议相对地址、外部主机及附加参数均不能作为开发目标。
	 * @param target 不允许配置的跳转地址
	 */
	@ParameterizedTest
	@ValueSource(strings = { "", "//evil.invalid/", "https://evil.invalid/", "http://localhost.evil.invalid:5175/",
			"http://localhost:5175/?next=https://evil.invalid", "http://user@localhost:5175/", "javascript:alert(1)",
			"http://localhost:5175/#fragment", "http://localhost:5175/other" })
	void rejectsUntrustedRedirectTargets(String target) {
		assertThatIllegalArgumentException().isThrownBy(() -> new LoginRedirectProperties(target));
	}

	/** 后端默认不提供 UI，直接访问根路径不能循环跳转。 */
	@Test
	void backendRootDoesNotLoopForSameOriginDeployment() {
		var response = new LoginLandingController(new LoginRedirectProperties(null)).frontendLanding();
		assertThat(response.getStatusCode().value()).isEqualTo(404);
		assertThat(response.getHeaders().getLocation()).isNull();
	}

	/** 既有本机退出根回调可桥接回独立前端。 */
	@Test
	void backendRootBridgesToConfiguredFrontend() {
		var response = new LoginLandingController(new LoginRedirectProperties("http://localhost:5175/"))
			.frontendLanding();
		assertThat(response.getStatusCode().value()).isEqualTo(302);
		assertThat(response.getHeaders().getLocation()).hasToString("http://localhost:5175/");
	}

	/**
	 * 请求参数和 Referer 不得覆盖部署配置的目标。
	 * @param properties 已校验的固定返回地址
	 * @param expected 预期响应中的跳转目标
	 * @throws Exception 成功处理器执行失败
	 */
	private void assertRedirect(LoginRedirectProperties properties, String expected) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addParameter("target", "https://evil.invalid/");
		request.addHeader("Referer", "https://evil.invalid/");
		MockHttpServletResponse response = new MockHttpServletResponse();
		new LoginSecurityConfiguration().loginAuthenticationSuccessHandler(properties)
			.onAuthenticationSuccess(request, response, new TestingAuthenticationToken("test", "unused"));
		assertThat(response.getRedirectedUrl()).isEqualTo(expected);
	}

}
