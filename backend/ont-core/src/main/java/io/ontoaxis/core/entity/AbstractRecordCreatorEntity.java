package io.ontoaxis.core.entity;

import io.ontoaxis.core.SupportRecordCreator;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

/**
 * 可选的可信创建人信息；内部无身份调用不伪造操作者。
 *
 * @author 乌草坡
 * @since 0.4.0
 */
@MappedSuperclass
public abstract class AbstractRecordCreatorEntity extends AbstractCreateTime implements SupportRecordCreator {

	private String creator;

	private String creatorId;

	@Override
	@Column(name = "creator", length = 25, updatable = false, comment = "创建人")
	public String getCreator() {
		return creator;
	}

	@Override
	public void setCreator(String creator) {
		this.creator = creator;
	}

	@Override
	@Column(name = "creator_id", length = 50, updatable = false, comment = "创建人ID")
	public String getCreatorId() {
		return creatorId;
	}

	@Override
	public void setCreatorId(String creatorId) {
		this.creatorId = creatorId;
	}

}
