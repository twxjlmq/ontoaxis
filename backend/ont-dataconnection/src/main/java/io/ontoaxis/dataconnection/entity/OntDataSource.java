package io.ontoaxis.dataconnection.entity;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.CatalogDTO;
import io.ontoaxis.dataconnection.dto.DataSourceDTO;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 数据源绑定数据库目录、文档原件或远程地址，负责人为登记者。 */
@Entity
@Table(name = "ont_data_source", comment = "数据源登记")
@Access(AccessType.FIELD)
@org.hibernate.annotations.DynamicUpdate
public class OntDataSource extends AbstractRecordEntity implements Auditable {

	@Column(length = 512)
	private String issuer;

	@Column(length = 255)
	private String subject;

	@Column(name = "owner_name", length = 255)
	private String owner;

	@Column(length = 80)
	private String name;

	@Column(name = "catalog_name", length = 128)
	private String catalog;

	@Column(length = 40)
	private String connector;

	@Column(name = "source_address", length = 1024)
	private String address;

	@jakarta.persistence.ManyToOne(fetch = jakarta.persistence.FetchType.LAZY)
	@jakarta.persistence.JoinColumn(name = "document_id")
	private OntSourceFile document;

	@jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
	@Column(name = "remote_auth_type", nullable = false, length = 16)
	private RemoteAuthType authType = RemoteAuthType.NONE;

	@Column(name = "remote_auth_ciphertext", columnDefinition = "text")
	private String encryptedAuth;

	@Column(name = "feishu_refresh_until")
	private Instant feishuRefreshUntil;

	@Column(name = "encrypted_credentials", columnDefinition = "text")
	private String encryptedCredentials;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "connection_parameters", nullable = false)
	private Map<String, String> parameters;

	@Column(length = 300)
	private String purpose;

	private boolean enabled;

	@Column(name = "created_at")
	private Instant createdAt;

	@Column(name = "updated_at")
	private Instant updatedAt;

	@Column(name = "content_version", nullable = false)
	private long contentVersion;

	@Version
	private long version;

	protected OntDataSource() {
	}

	/** 统一使用登录身份作为负责人。 */
	public OntDataSource(AuthenticatedIdentity actor, String name, CatalogDTO connection, String purpose) {
		this(UUID.randomUUID().toString(), actor, name, purpose);
		bind(connection);
	}

	/** 初始化各类来源共有的归属、名称和状态。 */
	public OntDataSource(String id, AuthenticatedIdentity actor, String name, String purpose) {
		setId(id);
		this.issuer = actor.issuer();
		this.subject = actor.subject();
		this.parameters = Map.of();
		this.enabled = true;
		this.createdAt = Instant.now();
		this.updatedAt = this.createdAt;
		this.name = name.strip();
		this.purpose = purpose.strip();
		this.owner = actor.recordName() == null ? actor.subject() : actor.recordName();
		RecordAuditUtils.created(this, actor);
	}

	/**
	 * 替换已验证的目录绑定，保留数据源标识、归属及启停状态。
	 * @param connection 目录和对应的凭据密文
	 */
	public void bind(CatalogDTO connection) {
		this.catalog = connection.catalog();
		this.connector = connection.connector();
		this.address = connection.address();
		this.encryptedCredentials = connection.encryptedCredentials();
		this.parameters = connection.parameters();
	}

	/** 文档按稳定标识关联原件，远程来源只保存校验过的公开地址。 */
	public void bindResource(io.ontoaxis.dataconnection.dto.ResourceBindingDTO binding, OntSourceFile document) {
		if (catalog != null)
			throw new BusinessException(400, "CONNECTOR_CHANGED", "不能更换数据源类型");
		if (binding.version() != null)
			this.contentVersion = version + 1;
		this.connector = binding.connector();
		this.address = document == null ? binding.target() : null;
		this.document = document;
		this.authType = binding.authType();
		this.feishuRefreshUntil = null;
		this.encryptedAuth = binding.encryptedAuth();
	}

	/** 仅内部读取原件标识或远程目标及其授权密文。 */
	public io.ontoaxis.dataconnection.dto.ResourceBindingDTO resourceBinding() {
		return new io.ontoaxis.dataconnection.dto.ResourceBindingDTO(getId(), connector,
				document == null ? address : documentId(), authType, encryptedAuth, version);
	}

	/**
	 * @return 最近一次绑定地址或授权时的配置版本，供快照与历史隔离使用
	 */
	public long getContentVersion() {
		return this.contentVersion;
	}

	public String documentId() {
		return document == null ? "" : document.getId();
	}

	/**
	 * @return 当前配置版本
	 */
	public long getVersion() {
		return this.version;
	}

	/** 是否允许访问来源。 */
	public boolean isEnabled() {
		return this.enabled;
	}

	/** 默认上传目录使用登记时的数据源名称。 */
	public String documentSourceName() {
		return this.name;
	}

	public boolean isResource() {
		return catalog == null;
	}

	/** 校验编辑或启停操作的预期版本。 */
	public void checkVersion(long expected) {
		if (expected != this.version)
			throw new BusinessException(409, "SOURCE_CHANGED", "数据源已变化，请刷新");
	}

	/** 修改展示信息，保留来源身份。 */
	public void update(AuthenticatedIdentity actor, String name, String purpose) {
		this.name = name.strip();
		this.purpose = purpose.strip();
		touch(actor);
	}

	/** 停用后禁止新的测试和浏览。 */
	public void switchEnabled(AuthenticatedIdentity actor, boolean enabled) {
		this.enabled = enabled;
		touch(actor);
	}

	private void touch(AuthenticatedIdentity actor) {
		RecordAuditUtils.updated(this, actor);
		this.updatedAt = Instant.now();
	}

	/**
	 * @return 限内部连接调用的目录绑定
	 */
	public CatalogDTO connection() {
		return new CatalogDTO(catalog, connector, address, encryptedCredentials, parameters);
	}

	/**
	 * @return 不含凭据的数据源摘要
	 */
	public DataSourceDTO view(String type, String endpoint) {
		return new DataSourceDTO(getId(), this.name, this.catalog == null ? "" : this.catalog, type,
				document == null ? endpoint : document.view().name(), documentId(), authType,
				this.encryptedCredentials != null, parameters, this.purpose, this.owner, this.enabled, this.version,
				new RecordAuditDTO(getCreatorId(), getCreator(), this.createdAt, getUpdaterId(), getUpdater(),
						this.updatedAt));
	}

}
