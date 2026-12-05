package io.ontoaxis.platform.audit;

/**
 * 提供跨模块的普通管理操作成功审计契约，不依赖业务表或具体实现模块。
 * <p>
 * 实现由应用装配，调用方先完成业务鉴权，并在同一数据源的已有短事务中调用。 同步持久化失败必须回滚本次业务变更；不得使用独立新事务、异步或提交后回调替代。
 * 此接口不是HTTP入口，不接受浏览器任意提交的审计事件。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface OperationAuditService {

	/**
	 * 在当前业务事务中记录一条成功操作；没有事务或审计不可用时拒绝。
	 * @param event 由资源拥有模块构造的最小审计事实
	 */
	void recordOperation(OperationAuditEvent event);

}
