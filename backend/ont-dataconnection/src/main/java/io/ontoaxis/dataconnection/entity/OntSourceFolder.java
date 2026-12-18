package io.ontoaxis.dataconnection.entity;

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
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.SourceFolderDTO;

/**
 * 个人文件逻辑目录，不映射磁盘路径。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "ont_source_folder")
public class OntSourceFolder extends AbstractRecordEntity implements Auditable {

	@Column(length = 512)
	private String issuer;

	@Column(length = 255)
	private String subject;

	@Column(name = "parent_id", length = 50)
	private String parentId;

	@Column(length = 80)
	private String name;

	@Column(name = "document_default", nullable = false)
	private boolean documentDefault;

	@Column(name = "document_source_id", length = 50)
	private String documentSourceId;

	@Version
	private long version;

	protected OntSourceFolder() {
	}

	/** 目录归属只从登录身份初始化。 */
	public OntSourceFolder(AuthenticatedIdentity actor, String parentId, String name) {
		setId(UUID.randomUUID().toString());
		this.issuer = actor.issuer();
		this.subject = actor.subject();
		update(parentId, name);
	}

	/** 已登记的来源按标识找回目录，不依赖当前名称和父级。 */
	public boolean belongsToDocument(String id) {
		return id != null && id.equals(this.documentSourceId);
	}

	/** 只在自动上传时分配，普通目录的移动和改名不改变归属。 */
	public void useForDocument(AuthenticatedIdentity actor, String id) {
		if (this.documentSourceId != null && !belongsToDocument(id))
			throw new io.ontoaxis.core.exception.BusinessException(409, "DOCUMENT_FOLDER_TAKEN",
					"同名目录已归属其他数据源，请明确选择上传目录");
		RecordAuditUtils.updated(this, actor);
		this.documentDefault = true;
		this.documentSourceId = id;
	}

	/** 新建来源时只关联自动分配且未被占用的上传目录。 */
	public void bindPendingDocument(AuthenticatedIdentity actor, String id, String sourceName) {
		if (this.documentDefault && this.documentSourceId == null && this.parentId == null
				&& this.name.equals(sourceName)) {
			this.documentSourceId = id;
			RecordAuditUtils.updated(this, actor);
		}
	}

	/** 调用方已在当前用户的目录树中验证层级。 */
	public void update(String parentId, String name) {
		this.parentId = parentId;
		this.name = name;
	}

	/**
	 * @return 不含身份签发信息的目录及审计摘要
	 */
	public SourceFolderDTO view() {
		return new SourceFolderDTO(getId(), this.parentId, this.name, this.version, RecordAuditDTO.from(this));
	}

}
