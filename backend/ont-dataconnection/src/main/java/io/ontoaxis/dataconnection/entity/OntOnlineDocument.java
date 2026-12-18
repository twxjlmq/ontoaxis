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
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import io.ontoaxis.dataconnection.dto.OnlineDocumentContentDTO;

/**
 * 来源最近一次成功同步的文档内容，每个来源只存储一份。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "ont_online_document", comment = "在线文档最新快照")
public class OntOnlineDocument extends AbstractRecordEntity implements Auditable {

	@Column(name = "source_id", length = 50, nullable = false)
	private String sourceId;

	@Column(name = "source_version", nullable = false)
	private long sourceVersion;

	@Column(name = "content_type", length = 64, nullable = false)
	private String contentType;

	@Column(nullable = false)
	private byte[] content;

	@Column(length = 64, nullable = false)
	private String sha256;

	@Column(name = "fetched_at", nullable = false)
	private Instant fetchedAt;

	@Version
	private long version;

	/**
	 * 供持久化框架还原快照。
	 */
	protected OntOnlineDocument() {
	}

	/**
	 * 初始化快照标识和所属来源。
	 * @param sourceId 已验证归属的来源标识
	 */
	public OntOnlineDocument(String sourceId) {
		setId(UUID.randomUUID().toString());
		this.sourceId = sourceId;
	}

	/**
	 * 返回当前持久化版本，用于阻止在途旧请求覆盖已经提交的结果。
	 * @return 快照版本
	 */
	public long revision() {
		return this.version;
	}

	/**
	 * 用本次成功读取替换当前快照，内容未变化时只更新读取时间。
	 * @param expectedVersion 来源内容绑定版本
	 * @param document 成功读取的文档
	 * @return 首次同步、配置变化、格式或正文发生变化时返回真
	 */
	public boolean replace(long expectedVersion, OnlineDocumentContentDTO document) {
		boolean changed = this.sourceVersion != expectedVersion || !document.sha256().equals(this.sha256)
				|| !document.contentType().equals(this.contentType);
		this.sourceVersion = expectedVersion;
		this.fetchedAt = document.fetchedAt();
		if (changed) {
			this.content = document.bytes().clone();
			this.sha256 = document.sha256();
			this.contentType = document.contentType();
		}
		return changed;
	}

	/**
	 * 返回脱离可变持久化实体的内容。
	 * @return 快照副本
	 */
	public OnlineDocumentContentDTO view() {
		return new OnlineDocumentContentDTO(this.contentType, this.content.clone(), this.sha256, this.fetchedAt,
				RecordAuditDTO.from(this));
	}

}
