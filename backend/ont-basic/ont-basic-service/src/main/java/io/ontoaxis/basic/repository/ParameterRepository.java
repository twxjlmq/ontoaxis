package io.ontoaxis.basic.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import io.ontoaxis.basic.entity.SysParameter;
import io.ontoaxis.core.repository.BaseRepository;

import org.springframework.data.jpa.repository.Lock;

/**
 * 查询受代码声明限制的参数配置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ParameterRepository extends BaseRepository<SysParameter> {

	/**
	 * @param codes 已注册编码
	 * @return 仅已注册的配置行
	 */
	List<SysParameter> findByCodeInOrderByCode(Collection<String> codes);

	/**
	 * 与配置修改互斥，确保新增操作检查的容量在当前事务内有效。
	 * @param code 声明编码
	 * @return 已锁定的参数配置
	 */
	@Lock(LockModeType.PESSIMISTIC_READ)
	Optional<SysParameter> findByCode(String code);

}
