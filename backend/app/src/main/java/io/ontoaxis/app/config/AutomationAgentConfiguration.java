package io.ontoaxis.app.config;

import java.util.List;
import java.util.Map;
import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.service.AgentReferences;
import io.ontoaxis.aip.service.PublishedAgentReader;
import io.ontoaxis.aip.service.AgentFunctionGateway;
import io.ontoaxis.access.security.BackgroundAuthorization;
import io.ontoaxis.automation.service.AutomationAgentGateway;
import io.ontoaxis.automation.service.AutomationAgentReferences;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 将自动化步骤接入正式版助手函数，每步独立会话，不留存对话正文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
public class AutomationAgentConfiguration {

	/**
	 * @param references 规则使用情况
	 * @return 助手删除保护
	 */
	@Bean
	AgentReferences automationAgentReferences(AutomationAgentReferences references) {
		return references::usesAgent;
	}

	/**
	 * @param reader 发布时预留助手版本
	 * @param gateway 已发布的只读助手函数
	 * @return 自动化的助手函数适配
	 */
	@Bean
	AutomationAgentGateway automationAgentGateway(PublishedAgentReader reader, AgentFunctionGateway gateway) {
		return new AutomationAgentGateway() {
			@Override
			public void requireReusableAnswer(AuthenticatedIdentity actor, String id, long release) {
				BackgroundAuthorization.withActor(actor, () -> {
					gateway.requireReusableAnswer(actor, id, release);
					return null;
				});
			}

			@Override
			public List<String> inputs(AuthenticatedIdentity actor, String id, long release, boolean reserve) {
				return BackgroundAuthorization.withActor(actor, () -> {
					if (reserve)
						reader.inputs(actor, id, release);
					var signature = gateway.validateForAutomation(actor, id, release);
					if (!signature.enabled())
						throw new BusinessException(409, "AGENT_FUNCTION_DISABLED", "请在助手中启用所选版本的只读函数调用");
					return signature.inputs();
				});
			}

			@Override
			public String invoke(AuthenticatedIdentity actor, String id, long release, String requestId,
					String question, Map<String, String> variables) {
				return BackgroundAuthorization.withActor(actor,
						() -> gateway
							.invoke(actor, id,
									new AgentRunDTO(requestId, requestId, release, null, question, List.of(),
											Map.copyOf(variables), true, false, Map.of(), false))
							.answer());
			}
		};
	}

}
