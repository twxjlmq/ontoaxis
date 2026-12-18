package io.ontoaxis.dataconnection.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.entity.AbstractRecordCreatorEntity;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.OnlineDocumentContentDTO;
import io.ontoaxis.dataconnection.dto.OnlineDocumentRecordDTO;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;

/**
 * 在线文档同步记录，不存储远程 URL、响应原文和认证信息。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "ont_online_document_record", comment = "在线文档同步记录")
public class OntOnlineDocumentRecord extends AbstractRecordCreatorEntity {

	@Column(name = "source_id", length = 50, nullable = false)
	private String sourceId;

	@Column(name = "source_version", nullable = false)
	private long sourceVersion;

	@Column(nullable = false)
	private boolean scheduled;

	@Column(nullable = false)
	private boolean success;

	@Column(nullable = false)
	private boolean changed;

	@Column(name = "content_type", length = 64, nullable = false)
	private String contentType;

	@Column(name = "size_bytes", nullable = false)
	private int size;

	@Column(length = 64, nullable = false)
	private String sha256;

	@Column(length = 128, nullable = false)
	private String message;

	@Column(length = 512, nullable = false)
	private String actor;

	@Column(name = "elapsed_ms", nullable = false)
	private long elapsedMs;

	@Column(name = "synced_at", nullable = false)
	private Instant syncedAt;

	/**
	 * 供持久化框架还原记录。
	 */
	protected OntOnlineDocumentRecord() {
	}

	/**
	 * 记录本次读取事实，失败时没有内容。
	 * @param actor 可信调用者
	 * @param source 已验证归属的数据源
	 * @param scheduled 是否由定时任务触发
	 * @param document 已读取内容，失败时为空
	 * @param changed 是否产生新内容
	 * @param message 受控描述
	 * @param elapsedMs 耗时毫秒
	 */
	public OntOnlineDocumentRecord(AuthenticatedIdentity actor, ResourceBindingDTO source, boolean scheduled,
			OnlineDocumentContentDTO document, boolean changed, String message, long elapsedMs) {
		setId(UUID.randomUUID().toString());
		this.sourceId = source.id();
		this.sourceVersion = source.version();
		this.scheduled = scheduled;
		this.success = document != null;
		this.changed = changed;
		this.contentType = document == null ? "" : document.contentType();
		this.size = document == null ? 0 : document.bytes().length;
		this.sha256 = document == null ? "" : document.sha256();
		this.message = message;
		RecordAuditUtils.created(this, scheduled ? null : actor);
		this.actor = scheduled ? "定时同步" : actor.recordName() == null ? actor.subject() : actor.recordName();
		this.elapsedMs = elapsedMs;
		this.syncedAt = Instant.now();
	}

	/**
	 * 构造对外可见的同步摘要。
	 * @return 记录摘要
	 */
	public OnlineDocumentRecordDTO view() {
		return new OnlineDocumentRecordDTO(getId(), this.sourceVersion, this.scheduled, this.success, this.changed,
				this.contentType, this.size, this.sha256, this.message, this.actor, this.elapsedMs, this.syncedAt,
				RecordAuditDTO.from(this));
	}

}
