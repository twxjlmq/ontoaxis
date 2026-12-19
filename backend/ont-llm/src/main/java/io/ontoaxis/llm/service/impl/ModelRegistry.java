package io.ontoaxis.llm.service.impl;

import java.util.HashSet;
import java.util.List;

import io.ontoaxis.llm.config.ModelPresetProperties;
import io.ontoaxis.llm.dto.LlmProviderDTO;
import io.ontoaxis.llm.dto.SaveLlmProviderDTO;
import io.ontoaxis.llm.entity.OntLlmProvider;
import io.ontoaxis.llm.integration.ModelConnection;
import io.ontoaxis.llm.integration.ModelEndpoint;
import io.ontoaxis.llm.repository.impl.ModelProviderStore;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.CredentialCipher;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理模型接入点的注册、可用模型和版本。模型推理在读事务结束后发起。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ModelRegistry {

	private final ModelProviderStore providers;

	private final ModelPresetProperties templates;

	private final CredentialCipher cipher;

	/**
	 * @param providers 注册仓储
	 * @param templates 预设服务商模板
	 * @param cipher 平台凭据加密组件
	 */
	public ModelRegistry(ModelProviderStore providers, ModelPresetProperties templates, CredentialCipher cipher) {
		this.cipher = cipher;
		this.providers = providers;
		this.templates = templates;
	}

	/**
	 * @return 不含密钥的管理清单
	 */
	@Transactional(readOnly = true)
	public List<LlmProviderDTO> list() {
		return this.providers.list().stream().map(this::describe).toList();
	}

	/** 仅向已授权的调用端提供实时连接信息。 */
	public record Provider(ModelConnection connection, List<String> models, boolean enabled) {
	}

	/**
	 * @param id 提供商标识
	 * @param version 调用方或管理页面保存的版本
	 * @return 经版本核对的运行连接，仅在调用阶段解密
	 */
	@Transactional(readOnly = true)
	public Provider loadProviderVersion(String id, long version) {
		var row = requireProviderVersion(id, version);
		var connection = new ModelConnection(ModelEndpoint.parse(row.endpoint()), decrypt(row));
		return new Provider(connection, row.models(), row.enabled());
	}

	private String decrypt(OntLlmProvider row) {
		return row.encryptedApiKey() == null ? null
				: this.cipher.decrypt(row.getId(), "llm", row.endpoint(), row.encryptedApiKey());
	}

	/**
	 * @param actor 可信操作人
	 * @param id 更新目标，新注册时为空
	 * @param input 管理页面提交的连接和模型
	 * @return 保存后的配置和版本，不包含明文或密文
	 */
	@Transactional
	public LlmProviderDTO save(AuthenticatedIdentity actor, String id, SaveLlmProviderDTO input) {
		if (input.models().size() != new HashSet<>(input.models()).size())
			throw new BusinessException(422, "MODEL_DUPLICATE", "请移除重复模型");
		var row = id == null ? new OntLlmProvider() : requireProviderVersion(id, input.version());
		String endpoint = ModelEndpoint.parse(input.endpoint().strip()).toASCIIString();
		if (input.preset() != null) {
			var preset = this.templates.presets().get(input.preset());
			if (preset == null || !endpoint.equals(preset.endpoint()))
				throw new BusinessException(422, "MODEL_PRESET", "服务商模板已变更，请重新选择");
		}
		String encrypted = credential(row, endpoint, input.apiKey(), input.clearApiKey());
		row.configure(actor, input.name().strip(), input.preset(), endpoint, encrypted, input.models(),
				input.enabled());
		return describe(this.providers.save(actor, row, id == null));
	}

	/** 获取模型目录前校验地址。对已保存的密钥，只有地址、版本均未变化时才允许沿用。 */
	@Transactional(readOnly = true)
	public ModelConnection lookup(String id, long version, String endpoint, String apiKey, boolean clear) {
		var uri = ModelEndpoint.parse(endpoint.strip());
		if (id != null && !clear && (apiKey == null || apiKey.isEmpty())) {
			var row = requireProviderVersion(id, version);
			checkKeyDestination(row, uri.toASCIIString());
			apiKey = decrypt(row);
		}
		return new ModelConnection(uri, clear ? null : apiKey);
	}

	/** 只在地址完全一致时沿用密钥，禁止通过改变接收地址获取历史密钥。 */
	private String credential(OntLlmProvider row, String endpoint, String supplied, boolean clear) {
		boolean replace = supplied != null && !supplied.isEmpty();
		if (clear && replace)
			throw new BusinessException(422, "MODEL_KEY", "请勿同时填写并清除密钥");
		if (clear)
			return null;
		if (replace)
			return this.cipher.encrypt(row.getId(), "llm", endpoint, supplied);
		checkKeyDestination(row, endpoint);
		return row.encryptedApiKey();
	}

	private void checkKeyDestination(OntLlmProvider row, String endpoint) {
		if (row.encryptedApiKey() != null && !endpoint.equals(row.endpoint()))
			throw new BusinessException(422, "MODEL_KEY", "变更地址时请重新填写密钥或明确清除");
	}

	/**
	 * @param actor 可信操作人
	 * @param id 删除目标
	 * @param version 已停用的配置版本
	 */
	@Transactional
	public void remove(AuthenticatedIdentity actor, String id, long version) {
		OntLlmProvider row = requireProviderVersion(id, version);
		if (row.enabled())
			throw new BusinessException(409, "MODEL_ENABLED", "请先停用该提供商");
		this.providers.delete(actor, row);
	}

	/**
	 * @param id 目标标识
	 * @param version 期望版本
	 * @return 当前配置，已变更时要求重新确认
	 */
	private OntLlmProvider requireProviderVersion(String id, long version) {
		return this.providers.find(id)
			.filter(row -> row.version() == version)
			.orElseThrow(() -> new BusinessException(409, "MODEL_CHANGED", "提供商已变更或删除，请重新选择模型"));
	}

	/**
	 * @param row 持久化记录
	 * @return 无密钥的配置快照
	 */
	private LlmProviderDTO describe(OntLlmProvider row) {
		return new LlmProviderDTO(row.getId(), row.name(), row.preset(), row.endpoint(), row.encryptedApiKey() != null,
				row.models(), row.enabled(), row.version(), RecordAuditDTO.from(row));
	}

}
