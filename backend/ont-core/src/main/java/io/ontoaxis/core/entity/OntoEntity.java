package io.ontoaxis.core.entity;

import java.io.Serializable;

/**
 * 描述可读写主键的实体契约，不依赖持久化框架。
 *
 * @param <PK> 可序列化的主键类型
 * @author 乌草坡
 * @since 0.1.0
 */
public interface OntoEntity<PK extends Serializable> {

	/**
	 * 获取主键值
	 * @return 主键
	 */
	PK getId();

	/**
	 * 设置主键
	 * @param id 主键ID
	 */
	void setId(PK id);

}
