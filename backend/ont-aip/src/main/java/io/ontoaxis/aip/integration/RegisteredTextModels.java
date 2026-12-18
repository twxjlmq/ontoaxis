package io.ontoaxis.aip.integration;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import io.ontoaxis.aip.service.impl.ModelRegistry;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.inference.TextModelGateway;
import io.ontoaxis.core.security.permission.PermissionEvaluator;

import org.springframework.stereotype.Component;

/**
 * 统一检查模型使用权限、注册版本、启用状态和调用预算。业务模块在调用前检查自身数据范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class RegisteredTextModels implements TextModelGateway {

	private final PermissionEvaluator permissions;

	private final ModelRegistry registry;

	private final ChatCompletionsClient client;

	/**
	 * @param permissions 当前调用身份的权限检查
	 * @param registry 版本化注册表
	 * @param client 有界文本调用
	 */
	public RegisteredTextModels(PermissionEvaluator permissions, ModelRegistry registry, ChatCompletionsClient client) {
		this.permissions = permissions;
		this.registry = registry;
		this.client = client;
	}

	@Override
	public Function<Map<String, String>, String> open(String providerId, long version, String model, String prompt) {
		this.permissions.checkPermission("system:llm-provider:execute");
		var provider = this.registry.get(providerId, version);
		if (!provider.enabled() || !provider.models().contains(model))
			throw new BusinessException(422, "MODEL_DISABLED", "提供商已停用或模型不可用，请重新选择");
		ModelConnection connection = provider.connection();
		long deadline = System.nanoTime() + Duration.ofSeconds(40).toNanos();
		AtomicInteger remaining = new AtomicInteger(100);
		return row -> {
			long nanos = deadline - System.nanoTime();
			if (nanos <= 0 || remaining.getAndDecrement() <= 0)
				throw new BusinessException(422, "MODEL_BUDGET", "单次查询超过 100 行或模型调用超时，请缩小读取范围");
			return this.client.complete(providerId, connection, model, prompt, row,
					Duration.ofNanos(Math.min(nanos, Duration.ofSeconds(12).toNanos())));
		};
	}

}
