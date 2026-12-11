package io.ontoaxis.core.service.impl;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

import io.ontoaxis.core.entity.BaseEntity;
import io.ontoaxis.core.repository.BaseRepository;
import io.ontoaxis.core.service.BaseService;

import org.springframework.transaction.annotation.Transactional;

/**
 * 实现基础实体服务，将持久化委托给仓储；不发布事件、不查询登录身份或执行授权。
 * <p>
 * 适用于简单实体用例；有业务不变量的服务应覆盖对应方法，组织完整事务和业务校验。
 * 变更通知由{@link io.ontoaxis.core.repository.jpa.AbstractJpaRepository}统一执行。
 * </p>
 *
 * @param <T> 实体类型
 * @param <R> 所属业务仓储接口
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class AbstractService<T extends BaseEntity, R extends BaseRepository<T>> implements BaseService<T> {

	protected final R baseRepository;

	/**
	 * @param baseRepository Spring注入的所属仓储，不由服务自行创建
	 */
	protected AbstractService(R baseRepository) {
		this.baseRepository = Objects.requireNonNull(baseRepository);
	}

	@Override
	@Transactional(readOnly = true)
	public T find(String id) {
		return this.baseRepository.find(id);
	}

	@Override
	@Transactional(readOnly = true)
	public List<T> finds() {
		return this.baseRepository.finds();
	}

	@Override
	@Transactional
	public <S extends T> S save(S entity) {
		return this.baseRepository.save(entity);
	}

	@Override
	@Transactional
	public Collection<T> batchSave(Collection<T> entities) {
		return this.baseRepository.batchSave(entities);
	}

	@Override
	@Transactional
	public void update(T entity) {
		this.baseRepository.update(entity);
	}

	@Override
	@Transactional
	public void batchUpdate(Collection<T> entities) {
		this.baseRepository.batchUpdate(entities);
	}

	@Override
	@Transactional
	public void delete(String id) {
		this.baseRepository.deleteById(id);
	}

	@Override
	@Transactional
	public void delete(T entity) {
		this.baseRepository.delete(entity);
	}

	@Override
	@Transactional
	public void delete(String... ids) {
		this.baseRepository.delete(ids);
	}

	@Override
	@Transactional
	public void delete(Collection<T> entities) {
		this.baseRepository.delete(entities);
	}

}
