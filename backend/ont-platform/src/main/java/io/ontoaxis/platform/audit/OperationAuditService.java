package io.ontoaxis.platform.audit;

/**
 * 提供跨模块的普通管理操作成功审计契约，不依赖业务表或具体实现模块。
 * <p>
 * 实现由应用装配，调用方先完成业务鉴权；业务写入应在其完整用例事务中调用，以使审计加入同一事务。 同步持久化失败必须回滚本次业务变更；不得使用独立新事务、异步或提交后回调替代。
 * 此接口不是HTTP入口，不接受浏览器任意提交的审计事件。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface OperationAuditService {

	/**
	 * 原子记录一条成功操作；加入现有业务事务，无外层事务时独立记录，审计不可用时拒绝。
	 * @param event 由资源拥有模块构造的最小审计事实
	 */
	void recordOperation(OperationAuditEvent event);

}
