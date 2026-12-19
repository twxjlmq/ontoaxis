package io.ontoaxis.llm.integration;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import io.ontoaxis.llm.dto.ChatModelDTO;
import io.ontoaxis.llm.service.ChatModelGateway;
import io.ontoaxis.llm.service.impl.ModelRegistry;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.permission.PermissionEvaluator;
import io.ontoaxis.llm.service.EmbeddingGateway;

import org.springframework.stereotype.Component;

/**
 * 统一检查模型使用权限、注册版本、启用状态和调用预算。业务模块在调用前检查自身数据范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class RegisteredTextModels implements TextModelGateway, ChatModelGateway, EmbeddingGateway {

	private final PermissionEvaluator permissions;

	@Override
	public float[] embed(String providerId, long version, String model, String text) {
		var connection = checkedConnection(providerId, version, model);
		float[] result = this.client.embedding(providerId, connection, model, text);
		checkedConnection(providerId, version, model);
		return result;
	}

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
		return prepareModelCall(providerId, version, model, prompt, null, false, null, null);
	}

	@Override
	public Function<Map<String, String>, String> open(ChatModelDTO definition, String instructions,
			boolean nativeTools) {
		return open(definition, instructions, nativeTools, null, null);
	}

	@Override
	public Function<Map<String, String>, String> open(ChatModelDTO definition, String instructions, boolean nativeTools,
			Consumer<String> onText) {
		return open(definition, instructions, nativeTools, onText, null);
	}

	@Override
	public Function<Map<String, String>, String> open(ChatModelDTO definition, String instructions, boolean nativeTools,
			Consumer<String> onText, BiConsumer<Integer, Integer> onUsage) {
		return prepareModelCall(definition.providerId(), definition.providerVersion(), definition.model(), instructions,
				definition, nativeTools, onText, onUsage);
	}

	/** 两种调用共用权限、模型状态与截止时间。 */
	private Function<Map<String, String>, String> prepareModelCall(String providerId, long version, String model,
			String prompt, ChatModelDTO definition, boolean nativeTools, Consumer<String> onText,
			BiConsumer<Integer, Integer> onUsage) {
		ModelConnection connection = checkedConnection(providerId, version, model);
		long deadline = System.nanoTime() + Duration.ofSeconds(40).toNanos();
		AtomicInteger remaining = new AtomicInteger(100);
		return row -> {
			ModelConnection current = definition == null ? connection : checkedConnection(providerId, version, model);
			long nanos = deadline - System.nanoTime();
			if (nanos <= 0 || remaining.getAndDecrement() <= 0)
				throw new BusinessException(422, "MODEL_BUDGET", "单次查询超过 100 行或模型调用超时，请缩小读取范围");
			Duration timeout = Duration.ofNanos(Math.min(nanos, Duration.ofSeconds(12).toNanos()));
			if (definition != null)
				return this.client.ask(current, definition, prompt, row, timeout, nativeTools, onText, onUsage);
			return this.client.complete(providerId, connection, model, prompt, row, timeout);
		};
	}

	/**
	 * @param providerId 提供商标识
	 * @param version 固定注册版本
	 * @param model 模型名称
	 * @return 权限和启用状态仍有效的连接，多步工具调用每步复核
	 */
	private ModelConnection checkedConnection(String providerId, long version, String model) {
		this.permissions.checkPermission("system:llm-provider:execute");
		var provider = this.registry.loadProviderVersion(providerId, version);
		if (!provider.enabled() || !provider.models().contains(model))
			throw new BusinessException(422, "MODEL_DISABLED", "提供商已停用或模型不可用，请重新选择");
		return provider.connection();
	}

}
