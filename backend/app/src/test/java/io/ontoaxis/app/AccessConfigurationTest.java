package io.ontoaxis.app;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import io.ontoaxis.access.config.IdentityAdmissionConfiguration;
import io.ontoaxis.access.IdentityAdmissionProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证访问模块独立完成属性注册，不依赖业务服务上的配置注解。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class IdentityAdmissionConfigurationTest {

	/** 模块配置须能独立注册并绑定稳定主体名单。 */
	@Test
	void registersAdmissionPropertiesWithoutBusinessService() {
		new ApplicationContextRunner().withUserConfiguration(IdentityAdmissionConfiguration.class)
			.withPropertyValues("ontoaxis.identity.allowed-subjects[0]=allowed")
			.run(context -> {
				assertThat(context).hasSingleBean(IdentityAdmissionProperties.class);
				assertThat(context.getBean(IdentityAdmissionProperties.class).allowedSubjects())
					.containsExactly("allowed");
			});
	}

	/** 缺省名单保持空集，不因注册方式调整而允许全部用户。 */
	@Test
	void bindsMissingSubjectsAsEmptyDenyList() {
		new ApplicationContextRunner().withUserConfiguration(IdentityAdmissionConfiguration.class)
			.run(context -> assertThat(context.getBean(IdentityAdmissionProperties.class).allowedSubjects()).isEmpty());
	}

}
