package io.ontoaxis.core.repository.jpa;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

import io.ontoaxis.core.entity.BaseEntity;

/**
 * 为UUID数据库主键提供统一String实体契约，JPA按字段访问并保留PG原生uuid类型。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@MappedSuperclass
public abstract class AbstractJpaEntity implements BaseEntity {

	/** 稳定UUID主键，API与通用仓储边界仍使用String。 */
	@Id
	@Column(name = "id", nullable = false)
	private UUID id;

	@Override
	public String getId() {
		return this.id == null ? null : this.id.toString();
	}

	@Override
	public void setId(String id) {
		this.id = id == null ? null : UUID.fromString(id);
	}

}
