package io.ontoaxis.core.entity;

import io.ontoaxis.core.SupportCreateTime;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 映射String主键与非空创建时间，创建时间由Hibernate生成。
 *
 * @author 乌草坡
 * @since 0.4.0
 */
@MappedSuperclass
public class AbstractCreateTime extends AbstractEntity implements SupportCreateTime {

	private LocalDateTime createTime;

	@Override
	@CreationTimestamp
	@Column(name = "create_time", nullable = false, updatable = false, comment = "创建时间")
	public LocalDateTime getCreateTime() {
		return createTime;
	}

	@Override
	public void setCreateTime(LocalDateTime createTime) {
		this.createTime = createTime;
	}

}
