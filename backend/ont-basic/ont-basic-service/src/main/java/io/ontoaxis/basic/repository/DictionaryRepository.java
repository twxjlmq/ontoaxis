package io.ontoaxis.basic.repository;

import io.ontoaxis.basic.entity.SysDictionary;
import io.ontoaxis.core.repository.BaseRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * 按字典编码和名称过滤并在数据库分页。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DictionaryRepository extends BaseRepository<SysDictionary> {

	/**
	 * @param code 编码片段
	 * @param name 名称片段
	 * @param page 受限页码和稳定排序
	 * @return 当前字典定义
	 */
	Page<SysDictionary> findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(String code, String name,
			Pageable page);

	/**
	 * @param code 稳定字典编码
	 * @return 是否已占用
	 */
	boolean existsByCode(String code);

}
