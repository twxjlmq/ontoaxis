package io.ontoaxis.basic.repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.pagination.AccessPage;

/**
 * 持久化统一操作类型，不负责权限执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface OperationTypeRepositoryOperations {

	/**
	 * 分页查询操作类型目录。
	 * @param query 搜索词
	 * @param page 页码
	 * @param pageSize 页大小
	 * @return 有界目录页
	 */
	AccessPage<OperationTypeDTO> findTypes(String query, int page, int pageSize);

	/**
	 * 读取有界目录快照。
	 * @return 包括停用项的有界目录
	 */
	List<OperationTypeDTO> findOperationTypes();

	/**
	 * @return 包含内置项和停用项的操作类型总数
	 */
	long countOperationTypes();

	/**
	 * 按稳定标识读取类型。
	 * @param id UUID格式ID
	 * @return 存在的类型
	 */
	Optional<OperationTypeDTO> findOperationTypeById(String id);

	/**
	 * 批量读取菜单引用类型。
	 * @param ids 至多50个规范UUID
	 * @return 按标识索引的存在类型
	 */
	Map<String, OperationTypeDTO> findByIds(Set<String> ids);

	/**
	 * 检查稳定编码是否已存在。
	 * @param code 稳定code
	 * @return 是否已存在
	 */
	boolean existsCode(String code);

	/**
	 * 新增目录记录。
	 * @param type 新目录项
	 * @param metadata 可信写入元数据
	 * @return 已持久化的快照
	 */
	OperationTypeDTO insert(OperationTypeDTO type, WriteMetadataDTO metadata);

	/**
	 * 修改操作类型。
	 * @param type 新状态
	 * @param metadata 可信写入元数据
	 * @return 已持久化的快照，目标不存在时为空
	 */
	Optional<OperationTypeDTO> update(OperationTypeDTO type, WriteMetadataDTO metadata);

	/**
	 * 检查菜单是否引用类型。
	 * @param id 类型ID
	 * @return 是否被任意菜单引用
	 */
	boolean isReferenced(String id);

	/**
	 * 删除无引用的非内置类型。
	 * @param id 类型ID
	 * @param metadata 可信写入元数据
	 * @return 删除是否成功
	 */
	boolean deleteType(String id, WriteMetadataDTO metadata);

}
