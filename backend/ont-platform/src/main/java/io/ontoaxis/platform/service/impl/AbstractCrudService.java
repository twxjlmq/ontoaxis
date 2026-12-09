package io.ontoaxis.platform.service.impl;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import io.ontoaxis.platform.dto.DataChangeMetadataDTO;
import io.ontoaxis.platform.event.DataChangeEvent;
import io.ontoaxis.platform.event.DataChangePublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 统一新增、修改、删除完成后的变更通知，不承担业务校验、事务或审计选择。
 * <p>
 * 子类在完整用例声明事务并调用模板执行实际写入。写入异常照常传播； 通知构造与投递异常被隔离。绕过模板直接写仓储不会自动产生事件。
 * </p>
 *
 * @param <T> 不可变业务数据对象类型，不要求支持审计
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class AbstractCrudService<T> {

	private static final Logger logger = LoggerFactory.getLogger(AbstractCrudService.class);

	private final DataChangePublisher dataChangePublisher;

	/**
	 * @param dataChangePublisher 通用变更发布能力
	 */
	protected AbstractCrudService(DataChangePublisher dataChangePublisher) {
		this.dataChangePublisher = dataChangePublisher;
	}

	/**
	 * 新增数据库生成标识等需要返回新快照的资源。
	 * @param writer 实际业务写入，异常不拦截
	 * @param metadata 新资源对应的变更元数据
	 * @return 实际创建的资源
	 */
	protected final T insert(Supplier<T> writer, Function<T, DataChangeMetadataDTO> metadata) {
		T created = writer.get();
		notifySafely(null, created, () -> metadata.apply(created));
		return created;
	}

	/**
	 * 新增已有完整标识和快照的资源。
	 * @param entity 待新增快照
	 * @param writer 实际持久化动作
	 * @param metadata 变更事实
	 * @return 新增快照
	 */
	protected final T insert(T entity, Consumer<T> writer, DataChangeMetadataDTO metadata) {
		return insert(() -> {
			writer.accept(entity);
			return entity;
		}, ignored -> metadata);
	}

	/**
	 * 执行更新，写入动作自行保证版本及引用约束。
	 * @param before 修改前快照
	 * @param writer 返回修改后快照的业务写入
	 * @param metadata 修改后快照对应的变更事实
	 * @return 修改后快照
	 */
	protected final T update(T before, Supplier<T> writer, Function<T, DataChangeMetadataDTO> metadata) {
		T after = writer.get();
		notifySafely(before, after, () -> metadata.apply(after));
		return after;
	}

	/**
	 * 删除后保留删除前快照用于通知，不再查询已删除资源。
	 * @param before 删除前快照
	 * @param writer 实际删除动作
	 * @param metadata 删除操作事实
	 */
	protected final void delete(T before, Runnable writer, DataChangeMetadataDTO metadata) {
		writer.run();
		notifyChange(before, null, metadata);
	}

	/**
	 * 完整特殊业务用例发生实际变化后使用相同通知通道，幂等无变化时不要调用。
	 * @param before 修改前快照，可为空
	 * @param after 修改后快照，可为空
	 * @param metadata 业务操作事实
	 */
	protected final void notifyChange(T before, T after, DataChangeMetadataDTO metadata) {
		notifySafely(before, after, () -> metadata);
	}

	/**
	 * 隔离通知辅助步骤，保持已执行写入的原有业务结果。
	 * @param before 修改前快照
	 * @param after 修改后快照
	 * @param metadata 元数据生成，不承担业务校验
	 */
	private void notifySafely(T before, T after, Supplier<DataChangeMetadataDTO> metadata) {
		try {
			this.dataChangePublisher.publish(new DataChangeEvent(before, after, metadata.get()));
		}
		catch (RuntimeException exception) {
			logger.warn("变更通知生成失败，分类={}", exception.getClass().getSimpleName());
		}
	}

}
