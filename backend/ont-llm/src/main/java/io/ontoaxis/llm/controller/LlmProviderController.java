package io.ontoaxis.llm.controller;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;

import io.ontoaxis.llm.config.ModelPresetProperties;
import io.ontoaxis.llm.dto.LlmProviderDTO;
import io.ontoaxis.llm.integration.ChatCompletionsClient;
import io.ontoaxis.llm.service.impl.ModelRegistry;
import io.ontoaxis.llm.vo.LlmProviderVO;
import io.ontoaxis.llm.vo.ModelChoiceVO;
import io.ontoaxis.llm.vo.ModelLookupVO;
import io.ontoaxis.llm.vo.ModelPresetVO;
import io.ontoaxis.llm.vo.ModelVersionVO;
import io.ontoaxis.llm.vo.SaveLlmProviderVO;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.web.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统管理中的模型注册入口，设计器通过独立使用权限读取精简的选项。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestController
@RequestMapping("/api/system/llm-provider")
@Tag(name = "llmProvider", description = "LLM 提供商")
public class LlmProviderController {

	private final ModelRegistry registry;

	private final ModelPresetProperties templates;

	private final CurrentIdentityProvider identity;

	private final ChatCompletionsClient client;

	/**
	 * @param registry 提供商管理
	 * @param templates 预设服务商
	 * @param identity 当前操作人
	 * @param client 测试连接使用的模型客户端
	 */
	public LlmProviderController(ModelRegistry registry, CurrentIdentityProvider identity, ChatCompletionsClient client,
			ModelPresetProperties templates) {
		this.templates = templates;
		this.registry = registry;
		this.identity = identity;
		this.client = client;
	}

	@GetMapping("/list")
	@Operation(operationId = "llmProviderList", summary = "列出已注册的模型提供商")
	@RequiresPermission(value = "system:llm-provider:read", label = "查看 LLM 提供商")
	public DataResponse<List<LlmProviderVO>> list() {
		return DataResponse.success(this.registry.list().stream().map(LlmProviderVO::from).toList());
	}

	@GetMapping("/presets")
	@Operation(operationId = "llmProviderPresets", summary = "列出预设服务商")
	@RequiresPermission(value = "system:llm-provider:read", label = "查看 LLM 提供商")
	public DataResponse<List<ModelPresetVO>> presets() {
		return DataResponse
			.success(this.templates.presets().entrySet().stream().sorted(Map.Entry.comparingByKey()).map(entry -> {
				var p = entry.getValue();
				return new ModelPresetVO(entry.getKey(), p.name(), p.endpoint(), p.models());
			}).toList());
	}

	@PostMapping("/discover")
	@Operation(operationId = "llmProviderDiscover", summary = "注册前读取模型目录")
	@RequiresPermission(value = "system:llm-provider:create", label = "注册 LLM 提供商")
	public DataResponse<List<String>> discover(@Valid @RequestBody ModelLookupVO body) {
		return directory(null, body);
	}

	@PostMapping("/{id}/discover")
	@Operation(operationId = "llmProviderDiscoverExisting", summary = "编辑时读取模型目录")
	@RequiresPermission(value = "system:llm-provider:update", label = "修改 LLM 提供商")
	public DataResponse<List<String>> discoverExisting(@Parameter(description = "提供商标识") @PathVariable String id,
			@Valid @RequestBody ModelLookupVO body) {
		return directory(id, body);
	}

	private DataResponse<List<String>> directory(String id, ModelLookupVO body) {
		var connection = this.registry.lookup(id, body.version(), body.endpoint(), body.apiKey(), body.clearApiKey());
		return DataResponse.success(this.client.discover(connection));
	}

	@GetMapping("/models")
	@Operation(operationId = "llmProviderModels", summary = "列出可供设计器选择的模型")
	@RequiresPermission(value = "system:llm-provider:execute", label = "使用已注册模型")
	public DataResponse<List<ModelChoiceVO>> models() {
		return DataResponse.success(this.registry.list()
			.stream()
			.filter(LlmProviderDTO::enabled)
			.map(p -> new ModelChoiceVO(p.id(), p.name(), p.models(), p.version()))
			.toList());
	}

	@PostMapping("/create")
	@Operation(operationId = "llmProviderCreate", summary = "注册模型提供商")
	@RequiresPermission(value = "system:llm-provider:create", label = "注册 LLM 提供商")
	public DataResponse<LlmProviderVO> create(@Valid @RequestBody SaveLlmProviderVO body) {
		return saveProvider(null, body);
	}

	@PostMapping("/{id}/update")
	@Operation(operationId = "llmProviderUpdate", summary = "更新模型清单及启用状态")
	@RequiresPermission(value = "system:llm-provider:update", label = "修改 LLM 提供商")
	public DataResponse<LlmProviderVO> update(@Parameter(description = "提供商标识") @PathVariable String id,
			@Valid @RequestBody SaveLlmProviderVO body) {
		return saveProvider(id, body);
	}

	private DataResponse<LlmProviderVO> saveProvider(String id, SaveLlmProviderVO body) {
		LlmProviderDTO saved = this.registry.save(this.identity.getCurrentIdentity(), id, body.toDTO());
		return DataResponse.success(LlmProviderVO.from(saved));
	}

	@PostMapping("/{id}/delete")
	@Operation(operationId = "llmProviderDelete", summary = "删除停用的提供商")
	@RequiresPermission(value = "system:llm-provider:delete", label = "删除 LLM 提供商")
	public BaseResponse delete(@Parameter(description = "提供商标识") @PathVariable String id,
			@Valid @RequestBody ModelVersionVO body) {
		this.registry.remove(this.identity.getCurrentIdentity(), id, body.version());
		return BaseResponse.success();
	}

	@PostMapping("/{id}/test")
	@Operation(operationId = "llmProviderTest", summary = "用固定内容测试首个登记模型")
	@RequiresPermission(value = "system:llm-provider:update", label = "修改 LLM 提供商")
	public BaseResponse test(@Parameter(description = "提供商标识") @PathVariable String id,
			@Valid @RequestBody ModelVersionVO body) {
		var provider = this.registry.loadProviderVersion(id, body.version());
		this.client.complete(id, provider.connection(), provider.models().getFirst(), "仅回复 OK", Map.of(),
				Duration.ofSeconds(10));
		return BaseResponse.success();
	}

}
