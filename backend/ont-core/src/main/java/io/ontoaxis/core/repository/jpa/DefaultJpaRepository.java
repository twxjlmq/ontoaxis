package io.ontoaxis.core.repository.jpa;

import java.util.UUID;

import jakarta.persistence.EntityManager;

import io.ontoaxis.core.entity.BaseEntity;
import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.core.event.DeleteEntityEvent;
import io.ontoaxis.core.event.SaveEntityEvent;
import io.ontoaxis.core.event.UpdateEntityEvent;
import io.ontoaxis.core.repository.BaseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.util.Assert;

/**
 * 在 Spring Data JPA 原生写入上补充 ID 初始化和实体变更事件。 由 Spring Data JPA 仓储工厂创建，事务及审计由各自的用例管理。
 *
 * @param <T> String 主键实体类型
 * @author 乌草坡
 * @since 0.4.0
 */
public class DefaultJpaRepository<T extends BaseEntity> extends SimpleJpaRepository<T, String>
		implements BaseRepository<T> {

	private static final Logger logger = LoggerFactory.getLogger(DefaultJpaRepository.class);

	private final JpaEntityInformation<T, ?> entityInformation;

	private ApplicationEventPublisher eventPublisher;

	/**
	 * @param entityInformation Spring Data 提供的实体映射
	 * @param entityManager Spring 管理的实体管理器
	 */
	public DefaultJpaRepository(JpaEntityInformation<T, ?> entityInformation, EntityManager entityManager) {
		super(entityInformation, entityManager);
		this.entityInformation = entityInformation;
	}

	/**
	 * @param eventPublisher 应用事件发布器
	 */
	void setEventPublisher(ApplicationEventPublisher eventPublisher) {
		this.eventPublisher = eventPublisher;
	}

	@Override
	public <S extends T> S save(S entity) {
		Assert.notNull(entity, "待保存实体不能为空");
		boolean creating = this.entityInformation.isNew(entity);
		if (entity.getId() == null || entity.getId().isBlank()) {
			entity.setId(UUID.randomUUID().toString());
			creating = true;
		}
		S saved = super.save(entity);
		publish(creating ? new SaveEntityEvent(saved) : new UpdateEntityEvent(saved));
		return saved;
	}

	@Override
	public void delete(T entity) {
		Assert.notNull(entity, "待删除实体不能为空");
		if (this.entityInformation.isNew(entity)) {
			return;
		}
		var stored = super.findById(entity.getId());
		if (stored.isPresent()) {
			super.delete(entity);
			publish(new DeleteEntityEvent(stored.get()));
		}
	}

	@Override
	public void deleteAllInBatch(Iterable<T> entities) {
		super.deleteAll(entities);
	}

	@Override
	public void deleteAllByIdInBatch(Iterable<String> ids) {
		super.deleteAllById(ids);
	}

	@Override
	public void deleteAllInBatch() {
		super.deleteAll();
	}

	/**
	 * @param change 实体变更事件
	 */
	private void publish(DataChangeEvent change) {
		try {
			this.eventPublisher.publishEvent(change);
		}
		catch (RuntimeException exception) {
			logger.warn("实体变更通知失败，分类={}", exception.getClass().getSimpleName());
		}
	}

}
