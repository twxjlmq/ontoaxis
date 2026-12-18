package io.ontoaxis.aip.entity;

import java.util.List;
import java.util.UUID;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 平台共享的模型提供商。保存连接信息、加密凭据和模型清单，供调用方按版本引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "ont_llm_provider", comment = "大语言模型提供商")
@Access(AccessType.FIELD)
public class OntLlmProvider extends AbstractRecordEntity implements Auditable {

	@Column(nullable = false, length = 80)
	private String name;

	@Column(length = 64)
	private String preset;

	@Column(nullable = false, length = 1024)
	private String endpoint;

	@Column(name = "encrypted_api_key", columnDefinition = "text")
	private String encryptedApiKey;

	@Column(nullable = false, length = 4096)
	private String models;

	@Column(nullable = false)
	private boolean enabled;

	@Version
	private Long version;

	public OntLlmProvider() {
		setId(UUID.randomUUID().toString());
	}

	/** 仅变更配置时更新版本。 */
	public void configure(AuthenticatedIdentity actor, String name, String preset, String endpoint,
			String encryptedApiKey, List<String> models, boolean enabled) {
		String modelList = String.join(",", models);
		if (java.util.Objects.equals(preset, this.preset) && name.equals(this.name) && endpoint.equals(this.endpoint)
				&& java.util.Objects.equals(this.encryptedApiKey, encryptedApiKey) && modelList.equals(this.models)
				&& this.enabled == enabled)
			return;
		this.preset = preset;
		this.endpoint = endpoint;
		this.encryptedApiKey = encryptedApiKey;
		this.name = name;
		this.models = modelList;
		this.enabled = enabled;
		if (this.version == null)
			RecordAuditUtils.created(this, actor);
		else
			RecordAuditUtils.updated(this, actor);
	}

	public String preset() {
		return this.preset;
	}

	public String endpoint() {
		return endpoint;
	}

	public String encryptedApiKey() {
		return encryptedApiKey;
	}

	public String name() {
		return this.name;
	}

	public List<String> models() {
		return List.of(this.models.split(","));
	}

	public boolean enabled() {
		return this.enabled;
	}

	public Long version() {
		return this.version;
	}

}
