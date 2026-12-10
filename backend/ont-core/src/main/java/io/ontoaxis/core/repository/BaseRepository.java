package io.ontoaxis.core.repository;

import io.ontoaxis.core.entity.BaseEntity;
import io.ontoaxis.core.entity.CapableManageEntities;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

/**
 * 查询具有String边界主键的实体，不承担权限控制。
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

}
