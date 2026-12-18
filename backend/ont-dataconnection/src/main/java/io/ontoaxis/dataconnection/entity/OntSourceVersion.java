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
import io.ontoaxis.dataconnection.dto.SourceVersionDTO;
import io.ontoaxis.dataconnection.dto.SourceVersionScopeDTO;

/**
 * 不可变的本地同步版本。保存提取后的结果，不保存远端授权、请求或原始接口响应。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "ont_source_version", comment = "远程来源的内容版本")
public class OntSourceVersion extends AbstractRecordCreatorEntity {

	@Column(name = "source_id", nullable = false, length = 50)
	private String sourceId;

	@Column(name = "endpoint_id", length = 50)
	private String endpointId;

	@Column(name = "source_version", nullable = false)
	private long sourceVersion;

	@Column(nullable = false)
	private long generation;

	@Column(name = "version_number", nullable = false)
	private long number;

	@Column(name = "content_type", nullable = false, length = 64)
	private String contentType;

	@Column(nullable = false)
	private byte[] content;

	@Column(name = "size_bytes", nullable = false)
	private int size;

	@Column(name = "record_count", nullable = false)
	private int recordCount;

	@Column(nullable = false, length = 64)
	private String sha256;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(nullable = false, length = 512)
	private String actor;

	@Column(name = "restored_from", nullable = false)
	private long restoredFrom;

	/**
	 * 用于持久化框架加载。
	 */
	protected OntSourceVersion() {
	}

	/**
	 * 已成功写入当前快照后创建不可变版本。
	 * @param owner 手动操作人，定时任务为空
	 * @param scope 数据来源及对应配置
	 * @param number 该来源条目的递增版本
	 * @param document 已校验内容
	 * @param recordCount 接口记录数量，在线文档为零
	 * @param restoredFrom 恢复自哪个版本，直接同步为零
	 */
	public OntSourceVersion(AuthenticatedIdentity owner, SourceVersionScopeDTO scope, long number,
			OnlineDocumentContentDTO document, int recordCount, long restoredFrom) {
		setId(UUID.randomUUID().toString());
		this.sourceId = scope.sourceId();
		this.sourceVersion = scope.sourceVersion();
		this.endpointId = scope.endpointId();
		this.generation = scope.generation();
		this.number = number;
		this.contentType = document.contentType();
		this.content = document.bytes().clone();
		this.size = this.content.length;
		this.sha256 = document.sha256();
		this.recordCount = recordCount;
		this.createdAt = Instant.now();
		RecordAuditUtils.created(this, owner);
		this.actor = owner == null ? "定时同步" : owner.recordName() == null ? owner.subject() : owner.recordName();
		this.restoredFrom = restoredFrom;
	}

	/**
	 * @return 供恢复和展示使用的元数据
	 */
	public SourceVersionDTO summary() {
		return new SourceVersionDTO(getId(), number, contentType, size, recordCount, sha256, createdAt, actor,
				restoredFrom, RecordAuditDTO.from(this));
	}

	/**
	 * @return 已隔离可变数组的正文
	 */
	public OnlineDocumentContentDTO content() {
		return new OnlineDocumentContentDTO(contentType, content.clone(), sha256, createdAt, RecordAuditDTO.from(this));
	}

}
