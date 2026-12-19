package io.ontoaxis.llm.config;

import java.net.URI;
import java.nio.file.Path;

import io.ontoaxis.core.security.CredentialCipher;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 独立的模型凭据密钥。沿用平台已有的部署密钥和本地开发策略，数据库中不存放主密钥。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
public class ModelCredentialConfiguration {

	@Bean
	CredentialCipher modelCredentialCipher(
			@Value("${ontoaxis.llm.credential-key:${ontoaxis.aip.credential-key:${ontoaxis.trino.credential-key:}}}") String key,
			@Value("${ontoaxis.trino.coordinator:http://127.0.0.1:18081}") URI coordinator) {
		return new CredentialCipher(key,
				"127.0.0.1".equals(coordinator.getHost()) ? Path.of(".local", "llm-credentials.key") : null,
				ModelCredentialConfiguration.class);
	}

}
