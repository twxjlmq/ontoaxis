package io.ontoaxis.dataconnection.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.SourceFileDTO;
import io.ontoaxis.web.storage.QuarantineStore.Receipt;

/**
 * 数据接入原件。不可覆盖，重传会得到新资源标识。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "ont_source_file", comment = "数据接入原件")
public class OntSourceFile extends AbstractRecordEntity implements Auditable {

	@Column(length = 512)
	private String issuer;

	@Column(length = 255)
	private String subject;

	@Column(name = "owner_name", length = 255)
	private String ownerName;

	@Column(length = 180)
	private String name;

	@Column(name = "display_name", length = 180)
	private String displayName;

	@Column(name = "folder_id", length = 50)
	private String folderId;

	@Column(name = "size_bytes")
	private long size;

	@Column(name = "storage_key")
	private UUID storageKey;

	@Column(length = 64)
	private String sha256;

	@Enumerated(EnumType.STRING)
	@Column(length = 24)
	private SourceFileState state;

	@Column(name = "created_at")
	private Instant createdAt;

	@Column(name = "updated_at")
	private Instant updatedAt;

	@Version
	private long version;

	protected OntSourceFile() {
	}

	/** 在读取请求流前登记独立的随机存储键。 */
	public OntSourceFile(AuthenticatedIdentity owner, String name, long size, String folderId) {
		setId(UUID.randomUUID().toString());
		this.issuer = owner.issuer();
		this.subject = owner.subject();
		this.ownerName = owner.recordName() == null ? owner.subject() : owner.recordName();
		this.name = name;
		this.folderId = folderId;
		this.size = size;
		this.storageKey = UUID.randomUUID();
		this.createdAt = Instant.now();
		transition(SourceFileState.UPLOADING);
	}

	private void transition(SourceFileState next) {
		this.state = next;
		this.updatedAt = Instant.now();
	}

	private BusinessException conflict() {
		return new BusinessException(409, "FILE_CONFLICT", "文件状态已变化或已被引用，请刷新");
	}

	/** 校验结果必须与当前预留记录一致。 */
	public void complete(Receipt receipt) {
		if (this.state != SourceFileState.UPLOADING || !this.storageKey.equals(receipt.key())
				|| this.size != receipt.size())
			throw conflict();
		this.sha256 = receipt.sha256();
		transition(SourceFileState.READY);
	}

	private boolean removable() {
		return this.state == SourceFileState.READY || this.state == SourceFileState.REMOVING
				|| this.state == SourceFileState.UPLOADING && this.updatedAt.plusSeconds(3600).isBefore(Instant.now());
	}

	/** 正常删除检查用户看到的版本；上传失败只允许清理本次未完成的预留。 */
	public void release(long expected, boolean aborted) {
		if (this.version != expected || (aborted ? this.state != SourceFileState.UPLOADING : !removable()))
			throw conflict();
		transition(SourceFileState.REMOVING);
	}

	/** 存储已确认移除，记录保留用于追溯。 */
	public void removed() {
		if (this.state != SourceFileState.REMOVING)
			throw conflict();
		this.folderId = null;
		transition(SourceFileState.REMOVED);
	}

	/** 只有已完成上传且版本匹配的文件允许整理，包括已经引用的原件。 */
	private void checkEditable(long expected) {
		if (this.version != expected || this.state != SourceFileState.READY && this.state != SourceFileState.BOUND)
			throw conflict();
	}

	/** 只更改显示名称，保留原始上传名称。 */
	public boolean rename(long expected, String name) {
		checkEditable(expected);
		if (!name.substring(name.lastIndexOf('.')).equalsIgnoreCase(this.name.substring(this.name.lastIndexOf('.'))))
			throw new BusinessException(400, "EXTENSION_CHANGED", "重命名时请保留原文件后缀");
		if (name.equals(this.displayName == null ? this.name : this.displayName))
			return false;
		this.displayName = name;
		this.updatedAt = Instant.now();
		return true;
	}

	/** 移动不改变存储键及引用身份。 */
	public boolean move(long expected, String folderId) {
		checkEditable(expected);
		if (java.util.Objects.equals(this.folderId, folderId))
			return false;
		this.folderId = folderId;
		this.updatedAt = Instant.now();
		return true;
	}

	/** 数据源引用与原件状态在同一事务变更，最后一个引用解除后才允许删除。 */
	public void markReferenced(AuthenticatedIdentity actor, boolean referenced) {
		receipt();
		RecordAuditUtils.updated(this, actor);
		transition(referenced ? SourceFileState.BOUND : SourceFileState.READY);
	}

	public UUID getStorageKey() {
		return this.storageKey;
	}

	public SourceFileDTO view() {
		return new SourceFileDTO(getId(), this.displayName == null ? this.name : this.displayName, this.name,
				this.folderId, this.size, this.sha256, this.state, this.version, removable(), new RecordAuditDTO(
						getCreatorId(), getCreator(), this.createdAt, getUpdaterId(), getUpdater(), this.updatedAt));
	}

	public Receipt receipt() {
		if (this.state != SourceFileState.READY && this.state != SourceFileState.BOUND)
			throw conflict();
		return new Receipt(this.storageKey, this.size, this.sha256);
	}

}
