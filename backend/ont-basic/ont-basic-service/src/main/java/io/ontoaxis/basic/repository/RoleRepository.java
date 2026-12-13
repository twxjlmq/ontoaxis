package io.ontoaxis.basic.repository;

import java.util.Optional;

import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.core.repository.BaseRepository;

import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * 由 Spring Data JPA 创建的角色实体仓储，复用通用 CRUD 和专用操作片段。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Primary
public interface RoleRepository
		extends BaseRepository<SysRole>, JpaSpecificationExecutor<SysRole>, RoleRepositoryOperations {

	/**
	 * @param code 稳定角色编码
	 * @return 匹配角色
	 */
	Optional<SysRole> findByCode(String code);

}
