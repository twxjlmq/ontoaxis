package io.ontoaxis.dataconnection.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.entity.AbstractRecordCreatorEntity;
import io.ontoaxis.dataconnection.dto.SourceActivityDTO;

/**
 * 仅记录受控操作摘要，不保存凭据、连接串、样例及外部异常原文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "ont_source_activity", comment = "数据源操作与连接检查历史")
@Access(AccessType.FIELD)
public class OntSourceActivity extends AbstractRecordCreatorEntity {

	@Column(name = "source_id", length = 50, nullable = false)
	private String sourceId;

	@Column(length = 16, nullable = false)
	private String category;

	@Column(length = 64, nullable = false)
	private String action;

	@Column(length = 512, nullable = false)
	private String actor;

	@Column(length = 1024, nullable = false)
	private String detail;

	@Column(nullable = false)
	private boolean success;

	@Column(name = "elapsed_ms", nullable = false)
	private long elapsedMs;

	@Column(name = "source_version", nullable = false)
	private long sourceVersion;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	protected OntSourceActivity() {
	}

	/** 操作人及版本均取自服务端。 */
	public OntSourceActivity(String sourceId, long sourceVersion, String actor, String category, String action,
			String detail, boolean success, long elapsedMs) {
		setId(UUID.randomUUID().toString());
		this.sourceId = sourceId;
		this.sourceVersion = sourceVersion;
		this.actor = actor;
		this.category = category;
		this.action = action;
		this.detail = detail;
		this.success = success;
		this.elapsedMs = elapsedMs;
		this.occurredAt = Instant.now();
	}

	/** 返回展示用副本。 */
	public SourceActivityDTO view() {
		return new SourceActivityDTO(getId(), action, actor, detail, success, elapsedMs, sourceVersion, occurredAt,
				RecordAuditDTO.from(this));
	}

}
