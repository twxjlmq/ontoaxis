package io.ontoaxis.basic.service;

import java.util.List;

import io.ontoaxis.basic.dto.SystemParameterDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;

/**
 * 管理允许在线修改的非敏感整数参数，提交后的新操作直接读取生效值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SystemParameterService {

	/**
	 * @return 参数声明及当前值
	 */
	List<SystemParameterDTO> findParameters();

	/**
	 * @param id 已登记的配置标识
	 * @param value 新的整数值
	 * @param version 预期版本
	 * @param metadata 可信操作人
	 * @return 保存后的生效值
	 */
	SystemParameterDTO update(String id, int value, int version, WriteMetadataDTO metadata);

	/**
	 * @return 当前写入事务允许的单个字典项数
	 */
	int getDictionaryItemLimit();

	/**
	 * @return 当前写入事务允许的操作类型总数
	 */
	int getOperationTypeLimit();

}
