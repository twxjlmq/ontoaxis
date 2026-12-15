package io.ontoaxis.basic.service;

import java.util.List;

import io.ontoaxis.basic.dto.DictionaryCommandDTO;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.DictionaryItemDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.pagination.AccessPage;

/**
 * 管理字典及同版本的选项，展示读取当前值，持久引用固定到发布版本。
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
	 * @param id 字典标识
	 * @param version 确认发布的编辑版本
	 * @param metadata 可信操作人
	 * @return 发布时的完整快照
	 */
	DictionaryDTO publish(String id, int version, WriteMetadataDTO metadata);

	/**
	 * @param id 字典标识
	 * @param version 运行固定的发布版本
	 * @return 对应的不可变定义，缺失时拒绝回退到当前定义
	 */
	DictionaryDTO getRelease(String id, int version);

	/**
	 * @param id 字典标识
	 * @param page 从一开始的页码
	 * @param pageSize 每页条数
	 * @return 已发布版本，按新到旧排列
	 */
	AccessPage<DictionaryDTO> findReleases(String id, int page, int pageSize);

	/**
	 * @param id 无发布引用的字典
	 * @param version 确认删除时的预期版本
	 * @param metadata 可信操作人
	 */
	void delete(String id, int version, WriteMetadataDTO metadata);

}
