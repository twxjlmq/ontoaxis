package io.ontoaxis.basic.service;

import java.util.List;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.basic.dto.OperationTypeCommandDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.OperationTypeDTO;

/**
 * 维护统一操作类型语义目录和菜单配置候选，目录停用不改变已有绑定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface OperationTypeService {

	/** 查看操作类型目录。 */

	/** 新增操作类型。 */

	/** 修改操作类型。 */

	/** 删除操作类型。 */

	/**
	 * 分页查询操作类型目录。
	 * @param query 搜索词
	 * @param page 从1开始页码
	 * @param pageSize 每页最多100
	 * @return 目录页
	 */
	AccessPage<OperationTypeDTO> findTypes(String query, int page, int pageSize);

	/**
	 * 菜单编辑读取包括停用项的有界目录。
	 * @return 类型候选
	 */
	List<OperationTypeDTO> findOperationTypeOptions();

	/**
	 * 新增操作类型。
	 * @param command 类型定义
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新建目录项
	 */
	OperationTypeDTO create(OperationTypeCommandDTO command, WriteMetadataDTO metadata);

	/**
	 * 按版本修改操作类型。
	 * @param id 类型ID
	 * @param command 版本和完整定义
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新版本目录项
	 */
	OperationTypeDTO update(String id, OperationTypeCommandDTO command, WriteMetadataDTO metadata);

	/**
	 * 删除无引用的非内置类型。
	 * @param id 无引用且非内置的目录项ID
	 * @param metadata 服务端审计身份及目标版本前置条件
	 */
	void delete(String id, WriteMetadataDTO metadata);

}
