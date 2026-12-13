package io.ontoaxis.basic.repository;

import java.util.List;

import io.ontoaxis.basic.entity.SysMenu;
import io.ontoaxis.core.repository.BaseRepository;

import org.springframework.context.annotation.Primary;

/**
 * 由 Spring Data JPA 创建的菜单实体仓储，复用通用 CRUD 和专用操作片段。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Primary
public interface MenuRepository extends BaseRepository<SysMenu>, MenuRepositoryOperations {

	/**
	 * @return 菜单树读取上限及用于检测超限的一条额外记录
	 */
	List<SysMenu> findFirst501ByOrderBySortOrderAscIdAsc();

}
