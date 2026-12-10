package io.ontoaxis.core.entity;

import java.util.Collection;
import java.util.List;

/**
 * 用于管理实体接口；由repository和service类去实现。
 *
 * @see io.ontoaxis.core.repository.BaseRepository
 * @see io.ontoaxis.core.service.BaseService
 * @author 乌草坡
 * @since 0.4.0
 */
public interface CapableManageEntities<T extends BaseEntity> {

	/**
	 * 根据稳定ID读取实体；不存在时返回null，JPA实现遵循当前持久化上下文的托管语义。
	 * @param id ID
	 * @return 返回实体对象
	 */
	T find(String id);

	/**
	 * 读取有界实体集合，超过实现声明上限时拒绝；大列表必须使用业务分页查询。
	 * @return 实体对象列表
	 */
	List<T> finds();

	/**
	 * 按JPA语义新增或合并实体，返回保存后的实例。
	 * @param entity 待保存实体
	 * @param <S> 具体实体类型
	 * @return 保存后的实体，调用方应使用返回值
	 */
	<S extends T> S save(S entity);

	/**
	 * 批量保存
	 * @param entities 实体集合
	 * @return 返回保存后的实体集合
	 */
	Collection<T> batchSave(Collection<T> entities);

	/**
	 * 更新已存在实体；保留创建信息并检查实现声明的版本。
	 * @param entity 实体
	 */
	void update(T entity);

	/**
	 * 批量更新
	 * @param entities 实体集合
	 */
	void batchUpdate(Collection<T> entities);

	/**
	 * 删除；根据ID删除
	 * @param id ID
	 */
	void delete(String id);

	/**
	 * @param entity 待删除实体，仓储执行适用的版本校验
	 */
	void delete(T entity);

	/**
	 * 根据ID数组批量删除
	 * @param ids ID数组
	 */
	void delete(String... ids);

	/**
	 * 批量删除；
	 * @param entities 实体集合
	 */
	void delete(Collection<T> entities);

}
