package io.ontoaxis.basic.repository;

import java.util.List;

import io.ontoaxis.basic.entity.SysOperationType;
import io.ontoaxis.core.repository.BaseRepository;

import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * 由 Spring Data JPA 创建的操作类型实体仓储，复用通用 CRUD 和专用操作片段。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Primary
public interface OperationTypeRepository extends BaseRepository<SysOperationType>,
		JpaSpecificationExecutor<SysOperationType>, OperationTypeRepositoryOperations {

	/**
	 * @return 操作类型目录及用于检测超限的一条额外记录
	 */
	List<SysOperationType> findFirst501ByOrderBySortOrderAscCodeAsc();

	/**
	 * @param code 稳定操作类型编码
	 * @return 编码是否已存在
	 */
	boolean existsByCode(String code);

}
