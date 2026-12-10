package io.ontoaxis.core.audit;

import io.ontoaxis.core.dto.OperationAuditDTO;

/**
 * 提供跨模块的普通管理操作成功审计契约，不依赖业务表或具体实现模块。
 * <p>
 * 由提交后的审计消费者调用，独立事务写入。消费者失败由监听入口记录并隔离， 不影响业务结果。直接调用此持久化契约仍可能抛出异常，业务服务不直接依赖它。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface OperationAuditService {

	/**
	 * 在独立事务记录一条辅助审计，失败抛出异常供消费者边界隔离。
	 * @param audit 由审计监听器从可信变更事实转换得到的白名单审计输入
	 */
	void recordOperation(OperationAuditDTO audit);

}
