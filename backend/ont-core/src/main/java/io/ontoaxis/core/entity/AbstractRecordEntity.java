package io.ontoaxis.core.entity;

import io.ontoaxis.core.SupportRecordUpdater;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 统一映射String主键以及创建、更新记录信息，供普通JPA实体复用。
 * <p>
 * 只提供映射与访问器，不读取登录上下文；可信来源及持久化由所属仓储负责。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@MappedSuperclass
public abstract class AbstractRecordEntity extends AbstractRecordCreatorEntity implements SupportRecordUpdater {

	private String updater;

	private String updaterId;

	private LocalDateTime updateTime;

	@Override
	@Column(name = "updater", length = 25, comment = "更新人")
	public String getUpdater() {
		return this.updater;
	}

	@Override
	public void setUpdater(String updater) {
		this.updater = updater;
	}

	@Override
	@Column(name = "updater_id", length = 50, comment = "更新人ID")
	public String getUpdaterId() {
		return this.updaterId;
	}

	@Override
	public void setUpdaterId(String updaterId) {
		this.updaterId = updaterId;
	}

	@Override
	@UpdateTimestamp
	@Column(name = "update_time", comment = "更新时间")
	public LocalDateTime getUpdateTime() {
		return this.updateTime;
	}

	@Override
	public void setUpdateTime(LocalDateTime updateTime) {
		this.updateTime = updateTime;
	}

}
