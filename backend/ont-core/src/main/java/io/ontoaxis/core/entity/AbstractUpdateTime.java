package io.ontoaxis.core.entity;

import io.ontoaxis.core.SupportUpdateTime;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 映射String主键与最近更新时间，不读取调用者身份。
 *
 * @author 乌草坡
 * @since 0.4.0
 */
@MappedSuperclass
public class AbstractUpdateTime extends AbstractEntity implements SupportUpdateTime {

	private LocalDateTime updateTime;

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
