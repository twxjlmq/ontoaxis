package io.ontoaxis.core.repository.jpa;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

import io.ontoaxis.core.SupportRecordCreator;
import io.ontoaxis.core.SupportRecordUpdater;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 为确有创建/更新信息列的实体提供可选JPA映射，不强制已有业务表新增字段。
 * <p>
 * JPA 管理记录时间，创建字段在更新时保持不变。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@MappedSuperclass
public abstract class AbstractJpaRecordEntity extends AbstractJpaEntity
		implements SupportRecordCreator, SupportRecordUpdater {

	/** 创建人显示名称。 */
	@Column(name = "creator", length = 255, updatable = false)
	private String creator;

	/** 创建人稳定主体标识。 */
	@Column(name = "creator_id", length = 255, updatable = false)
	private String creatorId;

	/** 创建时间。 */
	@CreationTimestamp
	@Column(name = "create_time", updatable = false)
	private LocalDateTime createTime;

	/** 最近更新人显示名称。 */
	@Column(name = "updater", length = 255)
	private String updater;

	/** 最近更新人稳定主体标识。 */
	@Column(name = "updater_id", length = 255)
	private String updaterId;

	/** 最近更新时间。 */
	@UpdateTimestamp
	@Column(name = "update_time")
	private LocalDateTime updateTime;

	@Override
	public String getCreator() {
		return this.creator;
	}

	@Override
	public void setCreator(String creator) {
		this.creator = creator;
	}

	@Override
	public String getCreatorId() {
		return this.creatorId;
	}

	@Override
	public void setCreatorId(String creatorId) {
		this.creatorId = creatorId;
	}

	@Override
	public LocalDateTime getCreateTime() {
		return this.createTime;
	}

	@Override
	public void setCreateTime(LocalDateTime createTime) {
		this.createTime = createTime;
	}

	@Override
	public String getUpdater() {
		return this.updater;
	}

	@Override
	public void setUpdater(String updater) {
		this.updater = updater;
	}

	@Override
	public String getUpdaterId() {
		return this.updaterId;
	}

	@Override
	public void setUpdaterId(String updaterId) {
		this.updaterId = updaterId;
	}

	@Override
	public LocalDateTime getUpdateTime() {
		return this.updateTime;
	}

	@Override
	public void setUpdateTime(LocalDateTime updateTime) {
		this.updateTime = updateTime;
	}

}
