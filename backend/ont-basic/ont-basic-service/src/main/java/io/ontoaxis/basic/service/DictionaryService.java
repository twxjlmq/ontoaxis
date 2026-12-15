package io.ontoaxis.basic.service;

import java.util.List;

import io.ontoaxis.basic.dto.DictionaryCommandDTO;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.DictionaryItemDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.pagination.AccessPage;

/**
 * 管理字典及多层字典项，保存后即可查询。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DictionaryService {

	/**
	 * @param query 编码或名称
	 * @param page 从一开始的页码
	 * @param pageSize 每页条数
	 * @return 包含停用定义的管理列表
	 */
	AccessPage<DictionaryDTO> findDictionaries(String query, int page, int pageSize);

	/**
	 * @param id 字典标识
	 * @return 仅当前可供新选择的展示项
	 */
	List<DictionaryItemDTO> findOptions(String id);

	/**
	 * @param command 初始定义
	 * @param metadata 可信操作人
	 * @return 首次保存的字典
	 */
	DictionaryDTO create(DictionaryCommandDTO command, WriteMetadataDTO metadata);

	/**
	 * @param id 字典标识
	 * @param command 带预期版本的完整定义
	 * @param metadata 可信操作人
	 * @return 更新后的字典
	 */
	DictionaryDTO update(String id, DictionaryCommandDTO command, WriteMetadataDTO metadata);

	/**
	 * @param id 目标字典
	 * @param version 确认删除时的预期版本
	 * @param metadata 可信操作人
	 */
	void delete(String id, int version, WriteMetadataDTO metadata);

}
