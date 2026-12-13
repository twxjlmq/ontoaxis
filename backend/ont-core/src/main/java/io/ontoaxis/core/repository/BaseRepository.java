package io.ontoaxis.core.repository;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import io.ontoaxis.core.entity.BaseEntity;
import io.ontoaxis.core.entity.CapableManageEntities;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

/**
 * 复用原生 JPA 仓储契约，并提供基础 Service 使用的实体管理方法。
 *
 * @param <T> 实体类型
 * @author 乌草坡
 * @since 0.1.0
 */
@NoRepositoryBean
public interface BaseRepository<T extends BaseEntity> extends JpaRepository<T, String>, CapableManageEntities<T> {

	@Override
	<S extends T> S save(S entity);

	@Override
	void delete(T entity);

	@Override
	default T find(String id) {
		return findById(id).orElse(null);
	}

	@Override
	default List<T> finds() {
		return findAll();
	}

	@Override
	default Collection<T> batchSave(Collection<T> entities) {
		return saveAll(entities);
	}

	@Override
	default void update(T entity) {
		batchUpdate(List.of(entity));
	}

	@Override
	default void batchUpdate(Collection<T> entities) {
		var ids = entities.stream().map(BaseEntity::getId).toList();
		if (ids.contains(null)
				|| findAllById(ids.stream().distinct().toList()).size() != ids.stream().distinct().count())
			throw new BusinessException(404, "ENTITY_NOT_FOUND", "实体不存在");
		saveAllAndFlush(entities);
	}

	@Override
	default void delete(String id) {
		deleteById(id);
	}

	@Override
	default void delete(String... ids) {
		deleteAllById(Arrays.asList(ids));
	}

	@Override
	default void delete(Collection<T> entities) {
		deleteAll(entities);
	}

}
