package io.ontoaxis.dataconnection.entity;

import java.time.Instant;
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
import io.ontoaxis.dataconnection.dto.ApiEndpointDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointResultDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointRulesDTO;
import io.ontoaxis.dataconnection.dto.SaveApiEndpointDTO;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * REST 接口配置及最近成功提取的记录。同步只更新行版本，配置更改才使现有任务版本失效。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "ont_api_endpoint", comment = "REST 来源的接口配置和最近一次成功提取的结果")
@Access(AccessType.FIELD)
public class OntApiEndpoint extends AbstractRecordEntity implements Auditable {

	@Column(name = "source_id", nullable = false, length = 50)
	private String sourceId;

	@Column(nullable = false, length = 80)
	private String name;

	@Column(nullable = false, length = 8)
	private String method;

	@Column(nullable = false, length = 512)
	private String path;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private ApiEndpointRulesDTO rules;

	@Column(nullable = false)
	private boolean enabled;

	@Column(name = "config_version", nullable = false)
	private long configVersion;

	@Column(name = "history_generation", nullable = false)
	private long historyGeneration;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Column(name = "config_updater", length = 255, nullable = false)
	private String configUpdater;

	@Column(name = "synced_at")
	private Instant syncedAt;

	@Column(name = "record_count", nullable = false)
	private int recordCount;

	@Column(columnDefinition = "text")
	private String snapshot;

	@Column(name = "snapshot_source_version")
	private Long snapshotSourceVersion;

	@Version
	private long version;

	/**
	 * 持久化框架恢复已有接口时使用。
	 */
	protected OntApiEndpoint() {
	}

	/**
	 * 创建接口，初始配置版本为零。
	 * @param sourceId 已校验的来源
	 */
	public OntApiEndpoint(String sourceId) {
		setId(UUID.randomUUID().toString());
		this.sourceId = sourceId;
	}

	/**
	 * 请求或映射规则变化后，旧快照不再表示当前接口。
	 * @param actor 操作人
	 * @param command 已校验的接口定义
	 */
	public void apply(AuthenticatedIdentity actor, SaveApiEndpointDTO command) {
		if (!command.method().equals(method) || !command.path().equals(path) || !command.rules().equals(rules)) {
			if (updatedAt != null)
				historyGeneration++;
			snapshot = null;
			recordCount = 0;
			syncedAt = null;
			snapshotSourceVersion = null;
		}
		name = command.name().strip();
		method = command.method();
		path = command.path();
		rules = command.rules();
		enabled = command.enabled();
		touch(actor);
	}

	/**
	 * 切换可调用状态。
	 * @param actor 操作人
	 */
	public void toggle(AuthenticatedIdentity actor) {
		enabled = !enabled;
		touch(actor);
	}

	/**
	 * 记录修改人及配置版本。
	 * @param actor 操作人
	 */
	private void touch(AuthenticatedIdentity actor) {
		if (updatedAt == null)
			RecordAuditUtils.created(this, actor);
		else {
			configVersion++;
			RecordAuditUtils.updated(this, actor);
		}
		updatedAt = Instant.now();
		configUpdater = actor.recordName() == null ? actor.subject() : actor.recordName();
	}

	/**
	 * 投影接口定义与同步摘要，不向列表返回同步正文。
	 * @return 不含同步正文的配置
	 */
	public ApiEndpointDTO view() {
		return new ApiEndpointDTO(getId(), name, method, path, rules, enabled, configVersion, updatedAt, configUpdater,
				syncedAt, recordCount, RecordAuditDTO.from(this));
	}

	/**
	 * 用于远程调用返回后检查同期写入。
	 * @return 包括同步写入在内的行版本
	 */
	public long revision() {
		return version;
	}

	/**
	 * @return 请求及提取规则版本，不受启停与改名影响
	 */
	public long historyGeneration() {
		return historyGeneration;
	}

	/**
	 * 替换接口最近一次成功提取结果。
	 * @param version 当次来源的内容绑定版本
	 * @param result 有界的映射结果
	 */
	public void replace(long version, ApiEndpointResultDTO result) {
		snapshotSourceVersion = version;
		snapshot = result.recordsJson();
		recordCount = result.recordCount();
		syncedAt = Instant.now();
	}

	/**
	 * 快照仅对同步时使用的来源版本有效。
	 * @param sourceVersion 当前来源的内容绑定版本
	 * @return 当前来源的最近一次同步结果
	 */
	public ApiEndpointResultDTO snapshot(long sourceVersion) {
		if (snapshot == null)
			throw new BusinessException(404, "API_SNAPSHOT_MISSING", "尚未同步该接口");
		if (snapshotSourceVersion != sourceVersion)
			throw new BusinessException(409, "API_SNAPSHOT_STALE", "来源已变更，请重新同步");
		return new ApiEndpointResultDTO("", snapshot, recordCount, syncedAt);
	}

}
